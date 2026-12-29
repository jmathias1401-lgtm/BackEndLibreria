package newfarma.marketing;

import newfarma.marketing.dto.*;
import newfarma.model.*;
import newfarma.productos.ProductoRepositoryJPA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MarketingService {

    private static final Logger log = LoggerFactory.getLogger(MarketingService.class);
    private static final Locale LOCALE_ES = new Locale("es", "PE");
    private static final DateTimeFormatter FECHA_ENTREGA_FMT = DateTimeFormatter.ofPattern("EEE d MMM", LOCALE_ES);

    private final BusquedaLogRepositoryJPA busquedaLogRepository;
    private final ProductoRecomendacionRepositoryJPA recomendacionRepository;
    private final ZonaEnvioRepositoryJPA zonaEnvioRepository;
    private final EnvioConsultaLogRepositoryJPA envioConsultaLogRepository;
    private final ProductoRepositoryJPA productoRepositoryJPA;

    public MarketingService(
            BusquedaLogRepositoryJPA busquedaLogRepository,
            ProductoRecomendacionRepositoryJPA recomendacionRepository,
            ZonaEnvioRepositoryJPA zonaEnvioRepository,
            EnvioConsultaLogRepositoryJPA envioConsultaLogRepository,
            ProductoRepositoryJPA productoRepositoryJPA) {
        this.busquedaLogRepository = busquedaLogRepository;
        this.recomendacionRepository = recomendacionRepository;
        this.zonaEnvioRepository = zonaEnvioRepository;
        this.envioConsultaLogRepository = envioConsultaLogRepository;
        this.productoRepositoryJPA = productoRepositoryJPA;
    }

    /**
     * Registra búsquedas (en especial Zero-Results) de forma completamente asíncrona
     * para no impactar la latencia de respuesta de la tienda.
     */
    @Async
    @Transactional
    public void registrarBusquedaAsync(BusquedaLogRequestDto dto) {
        try {
            if (dto == null || dto.getTermino() == null || dto.getTermino().trim().isEmpty()) {
                return;
            }
            String terminoLimpio = dto.getTermino().trim();
            if (terminoLimpio.length() > 200) {
                terminoLimpio = terminoLimpio.substring(0, 200);
            }
            BusquedaLog entry = BusquedaLog.builder()
                    .termino(terminoLimpio)
                    .filtrosJson(dto.getFiltrosJson())
                    .resultadosCount(dto.getResultadosCount() != null ? dto.getResultadosCount() : 0)
                    .origen(dto.getOrigen() != null ? dto.getOrigen() : "TIENDA_HOME")
                    .fecha(LocalDateTime.now())
                    .build();
            busquedaLogRepository.save(entry);
        } catch (Exception e) {
            log.warn("No se pudo registrar log de búsqueda (ignorado para no afectar UX): {}", e.getMessage());
        }
    }

    /**
     * Sugerencias predictivas rápidas (máx 8 productos + 5 marcas).
     */
    @Transactional(readOnly = true)
    public SugerenciasResponseDto obtenerSugerencias(String query) {
        if (query == null || query.trim().length() < 2) {
            return SugerenciasResponseDto.builder()
                    .marcas(Collections.emptyList())
                    .productos(Collections.emptyList())
                    .build();
        }
        String q = query.trim();
        List<String> marcas = productoRepositoryJPA.findMatchingBrandNames(q);
        List<Producto> prods = productoRepositoryJPA.findTopPredictiveMatches(q);

        List<SugerenciasResponseDto.ProductoSugeridoDto> sugeridos = prods.stream()
                .map(p -> SugerenciasResponseDto.ProductoSugeridoDto.builder()
                        .idproducto(p.getIdproducto())
                        .nombre(p.getNombre())
                        .marca(p.getLaboratorio() != null ? p.getLaboratorio().getNombrelaboratorio() : "Librería")
                        .presentacion(p.getPresentacion() != null ? p.getPresentacion().getNombrepresentacion() : "")
                        .precio(p.getPreciocaja() != null ? p.getPreciocaja() : p.getPrecioventa())
                        .stock(p.getStock() != null ? p.getStock() : 0)
                        .imagenPath(p.getImagen_path())
                        .build())
                .collect(Collectors.toList());

        return SugerenciasResponseDto.builder()
                .marcas(marcas)
                .productos(sugeridos)
                .build();
    }

    /**
     * Inicializa recomendaciones en segundo plano al arrancar SOLO si la tabla está vacía.
     */
    @Async
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initRecomendacionesSiVacia() {
        try {
            if (recomendacionRepository.count() == 0) {
                int inserted = recalcularRecomendaciones();
                log.info("Matriz inicial de recomendaciones cruzadas generada: {} pares.", inserted);
            }
        } catch (Exception e) {
            log.warn("Inicialización de recomendaciones omitida: {}", e.getMessage());
        }
    }

    /**
     * Job nocturno (3:00 AM) que recalcula la matriz de co-ocurrencia desde detalleventa.
     */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public int recalcularRecomendaciones() {
        recomendacionRepository.truncateAll();
        return recomendacionRepository.rebuildCoOccurrenceMatrix();
    }

    /**
     * Retorna recomendaciones cruzadas precalculadas ("Otros también llevaron").
     * Si un producto es nuevo y no tiene historial, completa con productos en stock.
     */
    @Transactional(readOnly = true)
    public List<Producto> obtenerRecomendaciones(List<Long> productIds, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 12));
        List<Long> validIds = productIds == null
                ? Collections.emptyList()
                : productIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());

        List<Producto> resultado = new ArrayList<>();
        Set<Long> yaIncluidos = new HashSet<>(validIds);

        if (!validIds.isEmpty()) {
            List<Object[]> recRows = recomendacionRepository.findTopRecommendedIds(validIds, safeLimit * 2);
            List<Long> recIds = new ArrayList<>();
            for (Object[] r : recRows) {
                if (r[0] != null) {
                    recIds.add(((Number) r[0]).longValue());
                }
            }
            if (!recIds.isEmpty()) {
                Map<Long, Producto> prodMap = productoRepositoryJPA.findAvailableByIds(recIds).stream()
                        .collect(Collectors.toMap(Producto::getIdproducto, p -> p));
                for (Long id : recIds) {
                    Producto p = prodMap.get(id);
                    if (p != null && yaIncluidos.add(p.getIdproducto())) {
                        resultado.add(p);
                        if (resultado.size() >= safeLimit) {
                            return resultado;
                        }
                    }
                }
            }
        }

        // Completar con productos populares en stock si faltan recomendaciones
        int faltantes = safeLimit - resultado.size();
        if (faltantes > 0) {
            List<Long> excl = new ArrayList<>(yaIncluidos);
            List<Producto> fallback = excl.isEmpty()
                    ? productoRepositoryJPA.findTopAvailableFallback(faltantes)
                    : productoRepositoryJPA.findPopularFallback(excl, faltantes);
            for (Producto p : fallback) {
                if (yaIncluidos.add(p.getIdproducto())) {
                    resultado.add(p);
                }
            }
        }
        return resultado;
    }

    /**
     * Lista zonas activas para el selector de cálculo de envío y fecha de entrega.
     */
    @Transactional(readOnly = true)
    public List<ZonaEnvio> listarZonasActivas() {
        return zonaEnvioRepository.findByActivoTrueOrderByTarifaAscCiudadAsc();
    }

    /**
     * Calcula costo de envío, umbral de envío gratis y fecha estimada de entrega según código postal o ciudad.
     */
    @Transactional(readOnly = true)
    public CalculoEnvioResponseDto calcularEnvio(String query, Double subtotal) {
        double sub = subtotal != null ? Math.max(0.0, subtotal) : 0.0;
        List<ZonaEnvio> activas = zonaEnvioRepository.findByActivoTrueOrderByTarifaAscCiudadAsc();
        if (activas.isEmpty()) {
            return CalculoEnvioResponseDto.builder()
                    .encontrada(false)
                    .ciudad(query != null ? query : "Baños")
                    .costoEnvio(0.0)
                    .envioGratis(true)
                    .etiquetaTiempo("Entrega estimada: Hoy")
                    .build();
        }

        ZonaEnvio seleccionada = null;
        if (query != null && !query.trim().isEmpty()) {
            List<ZonaEnvio> matches = zonaEnvioRepository.searchByQuery(query.trim());
            if (!matches.isEmpty()) {
                seleccionada = matches.get(0);
            } else {
                // Respaldo: zona nacional (00000) o última por tarifa
                seleccionada = activas.stream()
                        .filter(z -> "00000".equals(z.getCodigoPostal()))
                        .findFirst()
                        .orElse(activas.get(activas.size() - 1));
            }
        } else {
            seleccionada = activas.get(0);
        }

        double tarifa = seleccionada.getTarifa();
        double gratisDesde = seleccionada.getEnvioGratisDesde();
        boolean esGratis = tarifa == 0.0 || (gratisDesde > 0 && sub >= gratisDesde);
        double costoFinal = esGratis ? 0.0 : tarifa;
        double faltanteGratis = (!esGratis && gratisDesde > 0)
                ? Math.max(0.0, Math.round((gratisDesde - sub) * 100.0) / 100.0)
                : 0.0;

        String[] fechas = calcularEtiquetaEntrega(seleccionada.getDiasMin(), seleccionada.getDiasMax());

        return CalculoEnvioResponseDto.builder()
                .encontrada(true)
                .idzona(seleccionada.getIdzona())
                .codigoPostal(seleccionada.getCodigoPostal())
                .ciudad(seleccionada.getCiudad())
                .departamento(seleccionada.getDepartamento())
                .tarifaBase(tarifa)
                .costoEnvio(costoFinal)
                .envioGratis(esGratis)
                .envioGratisDesde(gratisDesde)
                .montoFaltanteEnvioGratis(faltanteGratis)
                .diasMin(seleccionada.getDiasMin())
                .diasMax(seleccionada.getDiasMax())
                .fechaEntregaEstimada(fechas[0])
                .etiquetaTiempo(fechas[1])
                .build();
    }

    @Async
    @Transactional
    public void registrarConsultaEnvioAsync(String terminoZona, Long zonaId, Double subtotal, Double costoEnvio) {
        try {
            if (terminoZona == null || terminoZona.trim().isEmpty()) return;
            envioConsultaLogRepository.save(EnvioConsultaLog.builder()
                    .terminoZona(terminoZona.trim())
                    .zonaId(zonaId)
                    .subtotalCarrito(subtotal != null ? subtotal : 0.0)
                    .costoEnvioCalculado(costoEnvio != null ? costoEnvio : 0.0)
                    .fecha(LocalDateTime.now())
                    .build());
        } catch (Exception e) {
            log.warn("No se pudo registrar consulta de envío: {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<StockEstadoDto> verificarStockProductos(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        return productoRepositoryJPA.findAllByIdList(productIds).stream()
                .map(p -> {
                    int s = p.getStock() != null ? p.getStock() : 0;
                    String estado = s <= 0 ? "AGOTADO" : (s <= 5 ? "ULTIMAS_UNIDADES" : "DISPONIBLE");
                    return StockEstadoDto.builder()
                            .idproducto(p.getIdproducto())
                            .nombre(p.getNombre())
                            .stock(s)
                            .estadoStock(estado)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MarketingKpiResponseDto obtenerKpisMarketing() {
        long totalBusquedas = 0L;
        long totalZero = 0L;
        List<Object[]> totals = busquedaLogRepository.getSearchTotals();
        if (totals != null && !totals.isEmpty() && totals.get(0) != null) {
            totalBusquedas = totals.get(0)[0] != null ? ((Number) totals.get(0)[0]).longValue() : 0L;
            totalZero = totals.get(0)[1] != null ? ((Number) totals.get(0)[1]).longValue() : 0L;
        }
        double tasaZero = totalBusquedas > 0
                ? Math.round((totalZero * 100.0 / totalBusquedas) * 10.0) / 10.0
                : 0.0;

        List<MarketingKpiResponseDto.TerminoBuscadoDto> zeroList = new ArrayList<>();
        for (Object[] r : busquedaLogRepository.findTopZeroResultsTerms()) {
            zeroList.add(MarketingKpiResponseDto.TerminoBuscadoDto.builder()
                    .termino(r[0] != null ? r[0].toString() : "")
                    .intentos(r[1] != null ? ((Number) r[1]).longValue() : 0L)
                    .ultimaFecha(r[2] != null ? r[2].toString() : "")
                    .build());
        }

        List<MarketingKpiResponseDto.TerminoBuscadoDto> topBuscados = new ArrayList<>();
        for (Object[] r : busquedaLogRepository.findTopSearchedTerms()) {
            topBuscados.add(MarketingKpiResponseDto.TerminoBuscadoDto.builder()
                    .termino(r[0] != null ? r[0].toString() : "")
                    .intentos(r[1] != null ? ((Number) r[1]).longValue() : 0L)
                    .build());
        }

        List<MarketingKpiResponseDto.ZonaConsultadaDto> topZonas = new ArrayList<>();
        for (Object[] r : envioConsultaLogRepository.findTopShippingQueries()) {
            topZonas.add(MarketingKpiResponseDto.ZonaConsultadaDto.builder()
                    .zona(r[0] != null ? r[0].toString() : "")
                    .consultas(r[1] != null ? ((Number) r[1]).longValue() : 0L)
                    .costoPromedio(r[2] != null ? Math.round(((Number) r[2]).doubleValue() * 100.0) / 100.0 : 0.0)
                    .build());
        }

        Long prodsConRec = recomendacionRepository.countDistinctProductosConRecomendacion();

        return MarketingKpiResponseDto.builder()
                .totalBusquedas(totalBusquedas)
                .totalZeroResults(totalZero)
                .tasaZeroResults(tasaZero)
                .productosConRecomendacion(prodsConRec != null ? prodsConRec : 0L)
                .topZeroResults(zeroList)
                .topBuscados(topBuscados)
                .topZonasEnvio(topZonas)
                .build();
    }

    private String[] calcularEtiquetaEntrega(int diasMin, int diasMax) {
        if (diasMax == 0) {
            return new String[]{"Hoy mismo", "Entrega el mismo día (Lun-Sáb hasta 7pm)"};
        }
        LocalDate minDate = sumarDiasHabiles(LocalDate.now(), diasMin);
        LocalDate maxDate = sumarDiasHabiles(LocalDate.now(), diasMax);
        if (diasMin == diasMax) {
            String f = minDate.format(FECHA_ENTREGA_FMT);
            return new String[]{f, "Llega aprox. " + f};
        }
        String rango = minDate.format(FECHA_ENTREGA_FMT) + " - " + maxDate.format(FECHA_ENTREGA_FMT);
        return new String[]{rango, "Entrega estimada: " + rango};
    }

    private LocalDate sumarDiasHabiles(LocalDate inicio, int dias) {
        LocalDate fecha = inicio;
        int sumados = 0;
        while (sumados < dias) {
            fecha = fecha.plusDays(1);
            if (fecha.getDayOfWeek() != DayOfWeek.SUNDAY) {
                sumados++;
            }
        }
        return fecha;
    }
}
