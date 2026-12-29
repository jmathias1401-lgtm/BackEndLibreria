package newfarma.reportes;

import newfarma.model.ConfiguracionMeta;
import newfarma.model.Venta;
import newfarma.reportes.dto.*;
import newfarma.utils.BaseResponse;
import newfarma.venta.VentaRepositoryJPA;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ReportesGerencialesService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbcTemplate;
    private final ConfiguracionMetaRepositoryJPA configRepo;
    private final VentaRepositoryJPA ventaRepo;

    public ReportesGerencialesService(JdbcTemplate jdbcTemplate,
                                      ConfiguracionMetaRepositoryJPA configRepo,
                                      VentaRepositoryJPA ventaRepo) {
        this.jdbcTemplate = jdbcTemplate;
        this.configRepo = configRepo;
        this.ventaRepo = ventaRepo;
    }

    public ConfiguracionMeta obtenerConfiguracion() {
        return configRepo.findById(1L).orElseGet(() -> ConfiguracionMeta.builder()
                .id(1L)
                .metaDiaria(1500.0)
                .margenMinimoAlerta(10.0)
                .diasStockoutCritico(7)
                .diasStockoutAmbar(10)
                .diasStockMuerto(90)
                .updatedAt(new Date())
                .build());
    }

    @Transactional
    public ConfiguracionMeta actualizarConfiguracion(ReportesActionsDto.ActualizarMetaRequestDto req) {
        ConfiguracionMeta cfg = obtenerConfiguracion();
        if (req.getMetaDiaria() != null && req.getMetaDiaria() > 0) {
            cfg.setMetaDiaria(round2(req.getMetaDiaria()));
        }
        if (req.getMargenMinimoAlerta() != null && req.getMargenMinimoAlerta() >= 0 && req.getMargenMinimoAlerta() < 100) {
            cfg.setMargenMinimoAlerta(round2(req.getMargenMinimoAlerta()));
        }
        if (req.getDiasStockoutCritico() != null && req.getDiasStockoutCritico() >= 1) {
            cfg.setDiasStockoutCritico(req.getDiasStockoutCritico());
        }
        if (req.getDiasStockoutAmbar() != null && req.getDiasStockoutAmbar() >= cfg.getDiasStockoutCritico()) {
            cfg.setDiasStockoutAmbar(req.getDiasStockoutAmbar());
        }
        if (req.getDiasStockMuerto() != null && req.getDiasStockMuerto() >= 7) {
            cfg.setDiasStockMuerto(req.getDiasStockMuerto());
        }
        cfg.setUpdatedAt(new Date());
        return configRepo.save(cfg);
    }

    // =========================================================================
    // 1. DASHBOARD EJECUTIVO EN TIEMPO REAL ("PULSO DEL DÍA")
    // =========================================================================
    public PulsoEjecutivoDto obtenerPulsoEjecutivo() {
        ConfiguracionMeta cfg = obtenerConfiguracion();

        // Ventas netas cobradas hoy (CONTADO), crédito emitido hoy (aparte, no entra a caja) y mismo día semana pasada
        Map<String, Object> hoyRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') AND (condicion_pago IS NULL OR condicion_pago <> 'CREDITO') THEN costoventa ELSE 0 END), 0) AS netas_hoy, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') AND (condicion_pago IS NULL OR condicion_pago <> 'CREDITO') THEN 1 ELSE 0 END), 0) AS cnt_hoy, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') AND condicion_pago = 'CREDITO' THEN costoventa ELSE 0 END), 0) AS credito_hoy, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') AND condicion_pago = 'CREDITO' THEN 1 ELSE 0 END), 0) AS credito_cnt_hoy, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = DATE_SUB(CURRENT_DATE, INTERVAL 7 DAY) AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') AND (condicion_pago IS NULL OR condicion_pago <> 'CREDITO') THEN costoventa ELSE 0 END), 0) AS netas_sem_pasada, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND estado_venta IN ('EXTORNADO', 'EXTORNADO_PARCIAL') THEN 1 ELSE 0 END), 0) AS anul_cnt, " +
                "  COALESCE(SUM(CASE WHEN DATE(fechaventa) = CURRENT_DATE AND estado_venta IN ('EXTORNADO', 'EXTORNADO_PARCIAL') THEN COALESCE(monto_extornado, 0) ELSE 0 END), 0) AS anul_monto " +
                "FROM venta");

        double ventasHoy = toDouble(hoyRow.get("netas_hoy"));
        int cntHoy = toInt(hoyRow.get("cnt_hoy"));
        double creditoHoyMonto = round2(toDouble(hoyRow.get("credito_hoy")));
        int creditoHoyCantidad = toInt(hoyRow.get("credito_cnt_hoy"));
        double facturadoTotalHoy = round2(ventasHoy + creditoHoyMonto);
        double ventasSemPasada = toDouble(hoyRow.get("netas_sem_pasada"));
        int anulacionesCnt = toInt(hoyRow.get("anul_cnt"));
        double anulacionesMonto = toDouble(hoyRow.get("anul_monto"));

        double metaDiaria = cfg.getMetaDiaria() != null && cfg.getMetaDiaria() > 0 ? cfg.getMetaDiaria() : 1500.0;
        double cumplimientoMetaPct = round2((ventasHoy / metaDiaria) * 100.0);
        double variacionSemanalPct = ventasSemPasada > 0
                ? round2(((ventasHoy - ventasSemPasada) / ventasSemPasada) * 100.0)
                : (ventasHoy > 0 ? 100.0 : 0.0);

        String semaforoVentas;
        if (cumplimientoMetaPct >= 80.0 || variacionSemanalPct >= -5.0 && ventasHoy > 0) {
            semaforoVentas = "VERDE";
        } else if (cumplimientoMetaPct >= 50.0 || variacionSemanalPct >= -20.0) {
            semaforoVentas = "AMBAR";
        } else {
            semaforoVentas = "ROJO";
        }

        // Utilidad bruta real hoy y mes (usa último costo de detallecompra; si no hay compra, fallback 70% precio venta)
        Map<String, Object> margenHoyRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(dv.total), 0) AS venta_dv, " +
                "  COALESCE(SUM((COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0)) * COALESCE(lc.ultimo_costo, dv.costounidad * 0.7)), 0) AS costo_est, " +
                "  COALESCE(SUM(CASE WHEN COALESCE(dv.descuentounidad, 0) > 0 THEN 1 ELSE 0 END), 0) AS desc_cnt, " +
                "  COALESCE(SUM(COALESCE(dv.descuentounidad, 0) * (COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0))), 0) AS desc_monto " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = dv.producto_idproducto " +
                "WHERE DATE(v.fechaventa) = CURRENT_DATE AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO')");

        double ventaDvHoy = toDouble(margenHoyRow.get("venta_dv"));
        double costoRealHoy = round2(toDouble(margenHoyRow.get("costo_est")));
        double baseVentaHoy = ventaDvHoy > 0 ? ventaDvHoy : ventasHoy;
        double utilidadBrutaHoy = round2(baseVentaHoy - costoRealHoy);
        double margenRealHoyPct = baseVentaHoy > 0 ? round2((utilidadBrutaHoy / baseVentaHoy) * 100.0) : 0.0;
        int descHoyCnt = toInt(margenHoyRow.get("desc_cnt"));
        double descHoyMonto = round2(toDouble(margenHoyRow.get("desc_monto")));

        Map<String, Object> margenMesRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(dv.total), 0) AS venta_dv, " +
                "  COALESCE(SUM((COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0)) * COALESCE(lc.ultimo_costo, dv.costounidad * 0.7)), 0) AS costo_est, " +
                "  COUNT(*) AS total_items, " +
                "  COALESCE(SUM(CASE WHEN lc.ultimo_costo IS NOT NULL THEN 1 ELSE 0 END), 0) AS items_con_costo " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = dv.producto_idproducto " +
                "WHERE YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO')");

        double ventaNetaMes = round2(toDouble(margenMesRow.get("venta_dv")));
        double costoRealMes = round2(toDouble(margenMesRow.get("costo_est")));
        double utilidadBrutaMes = round2(ventaNetaMes - costoRealMes);
        double margenRealMesPct = ventaNetaMes > 0 ? round2((utilidadBrutaMes / ventaNetaMes) * 100.0) : 0.0;
        int totalItemsMes = toInt(margenMesRow.get("total_items"));
        int itemsConCostoMes = toInt(margenMesRow.get("items_con_costo"));
        double coberturaCostoRealPct = totalItemsMes > 0 ? round2((itemsConCostoMes * 100.0) / totalItemsMes) : 0.0;

        double margenRef = baseVentaHoy > 0 ? margenRealHoyPct : margenRealMesPct;
        String semaforoMargen = evaluarSemaforoMargen(margenRef, cfg.getMargenMinimoAlerta());

        // Desglose por medio de pago hoy (solo CONTADO para cuadrar caja real)
        List<Map<String, Object>> pagoRows = jdbcTemplate.queryForList(
                "SELECT COALESCE(NULLIF(TRIM(metodo_pago), ''), 'EFECTIVO') AS metodo, " +
                "       COUNT(*) AS cnt, COALESCE(SUM(costoventa), 0) AS monto " +
                "FROM venta " +
                "WHERE DATE(fechaventa) = CURRENT_DATE " +
                "  AND (estado_venta IS NULL OR estado_venta <> 'EXTORNADO') " +
                "  AND (condicion_pago IS NULL OR condicion_pago <> 'CREDITO') " +
                "GROUP BY COALESCE(NULLIF(TRIM(metodo_pago), ''), 'EFECTIVO') " +
                "ORDER BY monto DESC");

        double efectivoHoy = 0.0;
        double digitalHoy = 0.0;
        List<PulsoEjecutivoDto.MetodoPagoItem> desglosePagos = new ArrayList<>();
        for (Map<String, Object> r : pagoRows) {
            String metodo = String.valueOf(r.get("metodo")).toUpperCase();
            int cnt = toInt(r.get("cnt"));
            double monto = round2(toDouble(r.get("monto")));
            if ("EFECTIVO".equals(metodo)) {
                efectivoHoy += monto;
            } else {
                digitalHoy += monto;
            }
            desglosePagos.add(PulsoEjecutivoDto.MetodoPagoItem.builder()
                    .metodo(metodo)
                    .cantidad(cnt)
                    .monto(monto)
                    .build());
        }
        double totalPagos = efectivoHoy + digitalHoy;
        double efectivoPct = totalPagos > 0 ? round2((efectivoHoy / totalPagos) * 100.0) : 0.0;
        double digitalPct = totalPagos > 0 ? round2((digitalHoy / totalPagos) * 100.0) : 0.0;

        // Semáforo anulaciones/descuentos
        String semaforoAnulaciones;
        if (anulacionesCnt >= 3 || descHoyCnt >= 10) {
            semaforoAnulaciones = "ROJO";
        } else if (anulacionesCnt >= 1 || descHoyCnt >= 5) {
            semaforoAnulaciones = "AMBAR";
        } else {
            semaforoAnulaciones = "VERDE";
        }

        // Alertas cruzadas resumidas
        int topQuiebre = contarTopSellersEnQuiebre(cfg.getDiasStockoutCritico());
        Map<String, Object> sunatRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(CASE WHEN estado_sunat = 'RECHAZADO' AND tipocomprobante_idtipocomprobante IN (1,2) THEN 1 ELSE 0 END), 0) AS rechazados, " +
                "  COALESCE(SUM(CASE WHEN estado_sunat = 'PENDIENTE' AND tipocomprobante_idtipocomprobante IN (1,2) THEN 1 ELSE 0 END), 0) AS pendientes " +
                "FROM venta");
        int compRechazados = toInt(sunatRow.get("rechazados"));
        int compPendientes = toInt(sunatRow.get("pendientes"));

        Integer ventasBajoCostoMesObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = dv.producto_idproducto " +
                "WHERE YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  AND dv.unidades > 0 AND (dv.total / dv.unidades) < lc.ultimo_costo", Integer.class);
        int ventasBajoCostoMes = ventasBajoCostoMesObj != null ? ventasBajoCostoMesObj : 0;

        Integer cot48hObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cotizacion " +
                "WHERE estado_cotizacion IN ('PENDIENTE', 'APROBADA') " +
                "  AND fecha_emision <= DATE_SUB(NOW(), INTERVAL 48 HOUR)", Integer.class);
        int cot48h = cot48hObj != null ? cot48hObj : 0;

        Integer creditosVencObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM venta " +
                "WHERE condicion_pago = 'CREDITO' AND COALESCE(saldo_pendiente, 0) > 0 " +
                "  AND COALESCE(fecha_vencimiento_pago, DATE_ADD(fechaventa, INTERVAL 15 DAY)) < CURRENT_DATE", Integer.class);
        int creditosVencidos = creditosVencObj != null ? creditosVencObj : 0;

        Integer stockMuertoCountObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM producto p " +
                "WHERE COALESCE(p.stock, 0) > 0 " +
                "  AND NOT EXISTS ( " +
                "    SELECT 1 FROM detalleventa dv " +
                "    JOIN venta v ON v.idventa = dv.venta_idventa " +
                "    WHERE dv.producto_idproducto = p.idproducto " +
                "      AND v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL ? DAY) " +
                "      AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  )", Integer.class, cfg.getDiasStockMuerto());
        int stockMuertoCount = stockMuertoCountObj != null ? stockMuertoCountObj : 0;

        Integer zeroResults7dObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM busqueda_log WHERE resultados_count = 0 AND fecha >= DATE_SUB(NOW(), INTERVAL 7 DAY)", Integer.class);
        int zeroResults7d = zeroResults7dObj != null ? zeroResults7dObj : 0;

        List<PulsoEjecutivoDto.MatrizDecisionItem> matriz = List.of(
                PulsoEjecutivoDto.MatrizDecisionItem.builder()
                        .indicador("Top Sellers con bajo stock")
                        .frecuencia("Diaria")
                        .riesgo("Perder ventas por agotado")
                        .decision("Emitir orden de reposición urgente")
                        .semaforo(topQuiebre > 0 ? "ROJO" : "VERDE")
                        .valorActual(topQuiebre + " en quiebre (<" + cfg.getDiasStockoutCritico() + "d)")
                        .ruta("/reports/riesgo-inventario")
                        .build(),
                PulsoEjecutivoDto.MatrizDecisionItem.builder()
                        .indicador("Stock muerto (+" + cfg.getDiasStockMuerto() + " días)")
                        .frecuencia("Semanal / Mensual")
                        .riesgo("Falta de liquidez / capital quieto")
                        .decision("Crear oferta, paquete o liquidación")
                        .semaforo(stockMuertoCount > 50 ? "AMBAR" : "VERDE")
                        .valorActual(stockMuertoCount + " productos")
                        .ruta("/reports/riesgo-inventario")
                        .build(),
                PulsoEjecutivoDto.MatrizDecisionItem.builder()
                        .indicador("Búsquedas sin resultados")
                        .frecuencia("Semanal")
                        .riesgo("Comprar productos sin demanda")
                        .decision("Incorporar esos títulos al catálogo")
                        .semaforo(zeroResults7d >= 5 ? "AMBAR" : "VERDE")
                        .valorActual(zeroResults7d + " en 7 días")
                        .ruta("/reports/embudo-comercial")
                        .build(),
                PulsoEjecutivoDto.MatrizDecisionItem.builder()
                        .indicador("Anulaciones / Descuentos hoy")
                        .frecuencia("Tiempo real")
                        .riesgo("Fugas de dinero o errores de caja")
                        .decision("Auditar turno y ajustar permisos")
                        .semaforo(semaforoAnulaciones)
                        .valorActual(anulacionesCnt + " anul. / " + descHoyCnt + " desc.")
                        .ruta("/dashboard")
                        .build(),
                PulsoEjecutivoDto.MatrizDecisionItem.builder()
                        .indicador("Comprobantes rechazados")
                        .frecuencia("Diaria")
                        .riesgo("Sanciones o desajuste contable")
                        .decision("Corregir y reenviar el documento")
                        .semaforo(compRechazados > 0 ? "ROJO" : (compPendientes > 0 ? "AMBAR" : "VERDE"))
                        .valorActual(compRechazados + " rech. / " + compPendientes + " pend.")
                        .ruta("/reports/auditoria-financiera")
                        .build()
        );

        String semaforoGlobal = "VERDE";
        if (topQuiebre > 0 || compRechazados > 0 || ventasBajoCostoMes > 0 || "ROJO".equals(semaforoAnulaciones)) {
            semaforoGlobal = "ROJO";
        } else if (compPendientes > 0 || cot48h > 0 || creditosVencidos > 0 || "AMBAR".equals(semaforoVentas) || "AMBAR".equals(semaforoMargen)) {
            semaforoGlobal = "AMBAR";
        }

        return PulsoEjecutivoDto.builder()
                .ventasNetasHoy(round2(ventasHoy))
                .cantidadVentasHoy(cntHoy)
                .metaDiaria(round2(metaDiaria))
                .cumplimientoMetaPct(cumplimientoMetaPct)
                .ventasMismoDiaSemanaPasada(round2(ventasSemPasada))
                .variacionSemanalPct(variacionSemanalPct)
                .semaforoVentas(semaforoVentas)
                .costoRealHoy(costoRealHoy)
                .utilidadBrutaHoy(utilidadBrutaHoy)
                .margenRealHoyPct(margenRealHoyPct)
                .ventaNetaMes(ventaNetaMes)
                .costoRealMes(costoRealMes)
                .utilidadBrutaMes(utilidadBrutaMes)
                .margenRealMesPct(margenRealMesPct)
                .coberturaCostoRealPct(coberturaCostoRealPct)
                .semaforoMargen(semaforoMargen)
                .efectivoHoy(round2(efectivoHoy))
                .digitalHoy(round2(digitalHoy))
                .efectivoPct(efectivoPct)
                .digitalPct(digitalPct)
                .creditoHoyMonto(creditoHoyMonto)
                .creditoHoyCantidad(creditoHoyCantidad)
                .facturadoTotalHoy(facturadoTotalHoy)
                .desglosePagosHoy(desglosePagos)
                .anulacionesHoyCantidad(anulacionesCnt)
                .anulacionesHoyMonto(round2(anulacionesMonto))
                .descuentosHoyCantidad(descHoyCnt)
                .descuentosHoyMonto(descHoyMonto)
                .semaforoAnulaciones(semaforoAnulaciones)
                .semaforoGlobal(semaforoGlobal)
                .topSellersEnQuiebre(topQuiebre)
                .comprobantesRechazados(compRechazados)
                .comprobantesPendientes(compPendientes)
                .ventasBajoCostoMes(ventasBajoCostoMes)
                .cotizacionesPendientes48h(cot48h)
                .creditosVencidos(creditosVencidos)
                .matrizDecision(matriz)
                .build();
    }

    // =========================================================================
    // 2. DASHBOARD DE RIESGO DE INVENTARIO (STOCKOUT VS DEAD STOCK)
    // =========================================================================
    public RiesgoInventarioDto obtenerRiesgoInventario(Integer diasDeadStockParam) {
        ConfiguracionMeta cfg = obtenerConfiguracion();
        int diasCritico = cfg.getDiasStockoutCritico();
        int diasAmbar = cfg.getDiasStockoutAmbar();
        int diasMuerto = (diasDeadStockParam != null && diasDeadStockParam >= 30) ? diasDeadStockParam : cfg.getDiasStockMuerto();

        // Valorización de inventario a costo
        Map<String, Object> invSummary = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(COALESCE(p.stock, 0) * COALESCE(lc.ultimo_costo, COALESCE(p.precioventa, 0) * 0.7)), 0) AS valor_costo " +
                "FROM producto p " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = p.idproducto " +
                "WHERE COALESCE(p.stock, 0) > 0");
        double valorInventarioCosto = round2(toDouble(invSummary.get("valor_costo")));

        // Velocidad de venta últimos 30 días para Top Sellers (o fallback últimos 30 días desde max venta si la tienda no vendió en último mes)
        List<Map<String, Object>> topRows = jdbcTemplate.queryForList(
                "SELECT p.idproducto, p.nombre, COALESCE(l.nombrelaboratorio, 'Sin marca') AS marca, " +
                "       COALESCE(p.stock, 0) AS stock_actual, " +
                "       SUM(GREATEST(COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0), 0)) AS vendidas_30d, " +
                "       COALESCE(lc.ultimo_costo, COALESCE(p.precioventa, 0) * 0.7) AS ultimo_costo " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "JOIN producto p ON p.idproducto = dv.producto_idproducto " +
                "LEFT JOIN laboratorio l ON l.idlaboratorio = p.laboratorio_idlaboratorio " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = p.idproducto " +
                "WHERE v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL 30 DAY) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "GROUP BY p.idproducto, p.nombre, l.nombrelaboratorio, p.stock, lc.ultimo_costo, p.precioventa " +
                "HAVING vendidas_30d > 0 " +
                "ORDER BY vendidas_30d DESC " +
                "LIMIT 60");

        int totalRojo = 0;
        int totalAmbar = 0;
        int totalVerde = 0;
        double sumDiasCobertura = 0.0;
        int countCobertura = 0;
        List<RiesgoInventarioDto.StockoutItem> stockoutItems = new ArrayList<>();

        for (Map<String, Object> r : topRows) {
            int stockActual = toInt(r.get("stock_actual"));
            int vendidas30d = toInt(r.get("vendidas_30d"));
            double ventaDiaria = vendidas30d / 30.0;
            double diasRestantes = ventaDiaria > 0 ? round1(stockActual / ventaDiaria) : 999.0;

            String semaforo;
            if (diasRestantes < diasCritico) {
                semaforo = "ROJO";
                totalRojo++;
            } else if (diasRestantes <= diasAmbar) {
                semaforo = "AMBAR";
                totalAmbar++;
            } else {
                semaforo = "VERDE";
                totalVerde++;
            }

            if (diasRestantes < 365) {
                sumDiasCobertura += diasRestantes;
                countCobertura++;
            }

            stockoutItems.add(RiesgoInventarioDto.StockoutItem.builder()
                    .idproducto(toLong(r.get("idproducto")))
                    .nombre(String.valueOf(r.get("nombre")))
                    .marca(String.valueOf(r.get("marca")))
                    .stockActual(stockActual)
                    .unidadesVendidas30d(vendidas30d)
                    .ventaDiariaProm(round2(ventaDiaria))
                    .diasStockRestante(diasRestantes)
                    .ultimoCosto(round2(toDouble(r.get("ultimo_costo"))))
                    .semaforo(semaforo)
                    .build());
        }

        // Priorizar los que tienen menor cobertura (y luego mayor rotación) y devolver Top 20
        stockoutItems.sort(Comparator
                .comparingDouble(RiesgoInventarioDto.StockoutItem::getDiasStockRestante)
                .thenComparing(Comparator.comparingInt(RiesgoInventarioDto.StockoutItem::getUnidadesVendidas30d).reversed()));
        List<RiesgoInventarioDto.StockoutItem> top20 = stockoutItems.size() > 20
                ? stockoutItems.subList(0, 20)
                : stockoutItems;

        double coberturaPromedio = countCobertura > 0 ? round1(sumDiasCobertura / countCobertura) : 0.0;

        // Dead Stock (+60 / +90 / +180 días sin venta y con stock > 0)
        List<Map<String, Object>> deadRows = jdbcTemplate.queryForList(
                "SELECT p.idproducto, p.nombre, COALESCE(l.nombrelaboratorio, 'Sin marca') AS marca, " +
                "       COALESCE(p.stock, 0) AS stock, " +
                "       COALESCE(lc.ultimo_costo, COALESCE(p.precioventa, 0) * 0.7) AS costo_unit, " +
                "       uv.ultima_venta, " +
                "       DATEDIFF(CURRENT_DATE, COALESCE(uv.ultima_venta, p.created_at, '2023-01-01')) AS dias_sin_venta " +
                "FROM producto p " +
                "LEFT JOIN laboratorio l ON l.idlaboratorio = p.laboratorio_idlaboratorio " +
                "LEFT JOIN ( " +
                "  SELECT dv.producto_idproducto, MAX(v.fechaventa) AS ultima_venta " +
                "  FROM detalleventa dv JOIN venta v ON v.idventa = dv.venta_idventa " +
                "  WHERE (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  GROUP BY dv.producto_idproducto " +
                ") uv ON uv.producto_idproducto = p.idproducto " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = p.idproducto " +
                "WHERE COALESCE(p.stock, 0) > 0 " +
                "  AND (uv.ultima_venta IS NULL OR uv.ultima_venta < DATE_SUB(CURRENT_DATE, INTERVAL ? DAY)) " +
                "ORDER BY (COALESCE(p.stock, 0) * COALESCE(lc.ultimo_costo, COALESCE(p.precioventa, 0) * 0.7)) DESC " +
                "LIMIT 100", diasMuerto);

        double capitalAtrapadoTotal = 0.0;
        List<RiesgoInventarioDto.DeadStockItem> deadItems = new ArrayList<>();
        for (Map<String, Object> r : deadRows) {
            int stock = toInt(r.get("stock"));
            double costo = round2(toDouble(r.get("costo_unit")));
            double cap = round2(stock * costo);
            int diasSinVenta = toInt(r.get("dias_sin_venta"));
            Object uvObj = r.get("ultima_venta");
            String ultimaVenta = uvObj != null ? uvObj.toString().substring(0, Math.min(10, uvObj.toString().length())) : "Nunca";

            String sem = diasSinVenta >= 180 ? "ROJO" : (diasSinVenta >= 90 ? "AMBAR" : "VERDE");
            capitalAtrapadoTotal += cap;

            deadItems.add(RiesgoInventarioDto.DeadStockItem.builder()
                    .idproducto(toLong(r.get("idproducto")))
                    .nombre(String.valueOf(r.get("nombre")))
                    .marca(String.valueOf(r.get("marca")))
                    .stock(stock)
                    .costoUnitario(costo)
                    .capitalAtrapado(cap)
                    .ultimaVenta(ultimaVenta)
                    .diasSinVenta(diasSinVenta)
                    .semaforo(sem)
                    .build());
        }

        return RiesgoInventarioDto.builder()
                .diasStockoutCritico(diasCritico)
                .diasStockoutAmbar(diasAmbar)
                .diasStockMuertoFiltro(diasMuerto)
                .valorInventarioCosto(valorInventarioCosto)
                .coberturaPromedioDias(coberturaPromedio)
                .totalRojo(totalRojo)
                .totalAmbar(totalAmbar)
                .totalVerde(totalVerde)
                .top20Stockout(top20)
                .totalProductosMuertos(deadItems.size())
                .capitalAtrapadoTotal(round2(capitalAtrapadoTotal))
                .stockMuerto(deadItems)
                .build();
    }

    // =========================================================================
    // 3. DASHBOARD DE RENDIMIENTO COMERCIAL Y EMBUDO
    // =========================================================================
    public EmbudoComercialDto obtenerEmbudoComercial() {
        // Cotizaciones
        Map<String, Object> cotRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COUNT(*) AS total, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion IN ('VENDIDA', 'CONVERTIDA') THEN 1 ELSE 0 END), 0) AS convertidas, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion = 'APROBADA' THEN 1 ELSE 0 END), 0) AS aprobadas, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion = 'PENDIENTE' THEN 1 ELSE 0 END), 0) AS pendientes, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion = 'RECHAZADA' THEN 1 ELSE 0 END), 0) AS rechazadas, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion = 'VENCIDA' THEN 1 ELSE 0 END), 0) AS vencidas, " +
                "  COALESCE(SUM(CASE WHEN estado_cotizacion IN ('PENDIENTE', 'APROBADA') AND fecha_emision <= DATE_SUB(NOW(), INTERVAL 48 HOUR) THEN 1 ELSE 0 END), 0) AS pend_48h " +
                "FROM cotizacion");

        int totalCot = toInt(cotRow.get("total"));
        int convCot = toInt(cotRow.get("convertidas"));
        int aprobCot = toInt(cotRow.get("aprobadas"));
        int pendCot = toInt(cotRow.get("pendientes"));
        int rechCot = toInt(cotRow.get("rechazadas"));
        int vencCot = toInt(cotRow.get("vencidas"));
        int pend48h = toInt(cotRow.get("pend_48h"));
        double tasaConversion = totalCot > 0 ? round2((convCot * 100.0) / totalCot) : 0.0;
        String semCot = pend48h >= 3 ? "ROJO" : ((totalCot > 0 && tasaConversion < 30.0) || pend48h > 0 ? "AMBAR" : "VERDE");

        // Zero-Results web
        Map<String, Object> busqRow = jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN resultados_count = 0 THEN 1 ELSE 0 END), 0) AS zero_cnt FROM busqueda_log");
        long totalBusq = toLongVal(busqRow.get("total"));
        long totalZero = toLongVal(busqRow.get("zero_cnt"));
        double tasaZero = totalBusq > 0 ? round2((totalZero * 100.0) / totalBusq) : 0.0;

        List<Map<String, Object>> zeroRows = jdbcTemplate.queryForList(
                "SELECT LOWER(TRIM(termino)) AS term, COUNT(*) AS intentos, MAX(fecha) AS ultima " +
                "FROM busqueda_log WHERE resultados_count = 0 " +
                "GROUP BY LOWER(TRIM(termino)) ORDER BY intentos DESC, ultima DESC LIMIT 15");
        List<EmbudoComercialDto.ZeroResultItem> topZero = new ArrayList<>();
        for (Map<String, Object> r : zeroRows) {
            topZero.add(EmbudoComercialDto.ZeroResultItem.builder()
                    .termino(String.valueOf(r.get("term")))
                    .intentos(toLongVal(r.get("intentos")))
                    .ultimaFecha(r.get("ultima") != null ? r.get("ultima").toString().substring(0, Math.min(16, r.get("ultima").toString().length())) : "")
                    .build());
        }

        // Ticket promedio (AOV) y unidades por ticket
        Map<String, Object> aovRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(AVG(CASE WHEN DATE(v.fechaventa) = CURRENT_DATE THEN v.costoventa END), 0) AS aov_hoy, " +
                "  COALESCE(AVG(CASE WHEN YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) THEN v.costoventa END), 0) AS aov_mes, " +
                "  COALESCE(AVG(CASE WHEN v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL 7 DAY) THEN v.costoventa END), 0) AS aov_sem_act, " +
                "  COALESCE(AVG(CASE WHEN v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL 14 DAY) AND v.fechaventa < DATE_SUB(CURRENT_DATE, INTERVAL 7 DAY) THEN v.costoventa END), 0) AS aov_sem_ant " +
                "FROM venta v " +
                "WHERE (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO')");

        double aovHoy = round2(toDouble(aovRow.get("aov_hoy")));
        double aovMes = round2(toDouble(aovRow.get("aov_mes")));
        double aovSemAct = round2(toDouble(aovRow.get("aov_sem_act")));
        double aovSemAnt = round2(toDouble(aovRow.get("aov_sem_ant")));

        Map<String, Object> uptRow = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(CASE WHEN DATE(v.fechaventa) = CURRENT_DATE THEN dv.unidades ELSE 0 END) / NULLIF(COUNT(DISTINCT CASE WHEN DATE(v.fechaventa) = CURRENT_DATE THEN v.idventa END), 0), 0) AS upt_hoy, " +
                "  COALESCE(SUM(CASE WHEN YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) THEN dv.unidades ELSE 0 END) / NULLIF(COUNT(DISTINCT CASE WHEN YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) THEN v.idventa END), 0), 0) AS upt_mes " +
                "FROM detalleventa dv JOIN venta v ON v.idventa = dv.venta_idventa " +
                "WHERE (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO')");

        double uptHoy = round2(toDouble(uptRow.get("upt_hoy")));
        double uptMes = round2(toDouble(uptRow.get("upt_mes")));
        String semAov = (aovSemAnt > 0 && aovSemAct < aovSemAnt * 0.85) ? "AMBAR" : "VERDE";

        // Desempeño por vendedor
        List<Map<String, Object>> vendRows = jdbcTemplate.queryForList(
                "SELECT e.idempleado, " +
                "       TRIM(CONCAT(COALESCE(p.nombre, ''), ' ', COALESCE(p.paterno, ''))) AS vendedor, " +
                "       COUNT(DISTINCT v.idventa) AS ventas_cnt, " +
                "       COALESCE(SUM(v.costoventa), 0) AS monto_mes, " +
                "       COALESCE((SELECT COUNT(*) FROM cotizacion c WHERE c.empleado_idempleado = e.idempleado AND c.estado_cotizacion IN ('PENDIENTE', 'APROBADA')), 0) AS cot_pend " +
                "FROM empleado e " +
                "JOIN persona p ON p.idpersona = e.persona_idpersona " +
                "LEFT JOIN venta v ON v.empleado_idempleado = e.idempleado " +
                "  AND YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "GROUP BY e.idempleado, p.nombre, p.paterno " +
                "ORDER BY monto_mes DESC");

        Map<Long, double[]> margenPorEmp = obtenerMargenYDescuentoPorEmpleadoMes();
        List<EmbudoComercialDto.VendedorEmbudoItem> vendedores = new ArrayList<>();
        for (Map<String, Object> r : vendRows) {
            Long idEmp = toLong(r.get("idempleado"));
            double[] md = margenPorEmp.getOrDefault(idEmp, new double[]{0.0, 0.0});
            double margenPct = round2(md[0]);
            double descMes = round2(md[1]);
            int cotPend = toInt(r.get("cot_pend"));
            String sem = (margenPct > 0 && margenPct < 10.0) ? "ROJO" : (cotPend >= 3 ? "AMBAR" : "VERDE");

            vendedores.add(EmbudoComercialDto.VendedorEmbudoItem.builder()
                    .idEmpleado(idEmp)
                    .vendedor(String.valueOf(r.get("vendedor")))
                    .ventasCerradasMes(toInt(r.get("ventas_cnt")))
                    .montoVendidoMes(round2(toDouble(r.get("monto_mes"))))
                    .margenPromedioPct(margenPct)
                    .descuentosAplicadosMes(descMes)
                    .cotizacionesPendientes(cotPend)
                    .semaforo(sem)
                    .build());
        }

        return EmbudoComercialDto.builder()
                .totalCotizaciones(totalCot)
                .cotizacionesConvertidas(convCot)
                .cotizacionesAprobadas(aprobCot)
                .cotizacionesPendientes(pendCot)
                .cotizacionesRechazadas(rechCot)
                .cotizacionesVencidas(vencCot)
                .cotizacionesPendientesMas48h(pend48h)
                .tasaConversionPct(tasaConversion)
                .semaforoCotizaciones(semCot)
                .totalBusquedasWeb(totalBusq)
                .totalZeroResultsWeb(totalZero)
                .tasaZeroResultsPct(tasaZero)
                .topZeroResults(topZero)
                .ticketPromedioHoy(aovHoy)
                .unidadesPorTicketHoy(uptHoy)
                .ticketPromedioMes(aovMes)
                .unidadesPorTicketMes(uptMes)
                .ticketPromedioSemanaActual(aovSemAct)
                .ticketPromedioSemanaAnterior(aovSemAnt)
                .semaforoAov(semAov)
                .desempenoVendedores(vendedores)
                .build();
    }

    // =========================================================================
    // 4. REPORTE DE AUDITORÍA Y SALUD FINANCIERA
    // =========================================================================
    public AuditoriaFinancieraDto obtenerAuditoriaFinanciera() {
        ConfiguracionMeta cfg = obtenerConfiguracion();
        double margenMin = cfg.getMargenMinimoAlerta();

        // 1. Cuentas por cobrar / créditos
        List<Map<String, Object>> credRows = jdbcTemplate.queryForList(
                "SELECT v.idventa, CONCAT(COALESCE(v.serie,''), '-', COALESCE(v.correlativo,'')) AS comprobante, " +
                "       TRIM(CONCAT(COALESCE(p.nombre,''), ' ', COALESCE(p.paterno,''))) AS cliente, " +
                "       COALESCE(CAST(p.ruc AS CHAR), CAST(p.dni AS CHAR), '-') AS doc, " +
                "       v.fechaventa, " +
                "       COALESCE(v.fecha_vencimiento_pago, DATE_ADD(v.fechaventa, INTERVAL 15 DAY)) AS venc, " +
                "       DATEDIFF(CURRENT_DATE, COALESCE(v.fecha_vencimiento_pago, DATE_ADD(v.fechaventa, INTERVAL 15 DAY))) AS dias_atraso, " +
                "       COALESCE(v.costoventa, 0) AS total, " +
                "       COALESCE(v.saldo_pendiente, 0) AS saldo " +
                "FROM venta v " +
                "LEFT JOIN cliente c ON c.idcliente = v.cliente_idcliente " +
                "LEFT JOIN persona p ON p.idpersona = c.persona_idpersona " +
                "WHERE v.condicion_pago = 'CREDITO' AND COALESCE(v.saldo_pendiente, 0) > 0 " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "ORDER BY dias_atraso DESC");

        double totalPorCobrar = 0, montoAlDia = 0, monto1a15 = 0, monto16a30 = 0, montoMas30 = 0;
        List<AuditoriaFinancieraDto.CreditoPendienteItem> creditos = new ArrayList<>();
        for (Map<String, Object> r : credRows) {
            double saldo = round2(toDouble(r.get("saldo")));
            int dias = toInt(r.get("dias_atraso"));
            totalPorCobrar += saldo;
            String rango, sem;
            if (dias <= 0) {
                rango = "Al día";
                sem = "VERDE";
                montoAlDia += saldo;
            } else if (dias <= 15) {
                rango = "1-15 días";
                sem = "AMBAR";
                monto1a15 += saldo;
            } else if (dias <= 30) {
                rango = "16-30 días";
                sem = "AMBAR";
                monto16a30 += saldo;
            } else {
                rango = "+30 días";
                sem = "ROJO";
                montoMas30 += saldo;
            }
            creditos.add(AuditoriaFinancieraDto.CreditoPendienteItem.builder()
                    .idVenta(toLong(r.get("idventa")))
                    .comprobante(String.valueOf(r.get("comprobante")))
                    .cliente(String.valueOf(r.get("cliente")))
                    .documento(String.valueOf(r.get("doc")))
                    .fechaVenta(fmtDate(r.get("fechaventa")))
                    .fechaVencimiento(fmtDate(r.get("venc")))
                    .diasAtraso(Math.max(dias, 0))
                    .rangoAntiguedad(rango)
                    .totalVenta(round2(toDouble(r.get("total"))))
                    .saldoPendiente(saldo)
                    .semaforo(sem)
                    .build());
        }
        String semCred = montoMas30 > 0 ? "ROJO" : ((monto1a15 + monto16a30) > 0 ? "AMBAR" : "VERDE");

        // 2. Ventas bajo el costo o margen mínimo (últimos 60 días, hasta 50 alertas)
        List<Map<String, Object>> margenRows = jdbcTemplate.queryForList(
                "SELECT v.idventa, CONCAT(COALESCE(v.serie,''), '-', COALESCE(v.correlativo,'')) AS comprobante, " +
                "       v.fechaventa, " +
                "       TRIM(CONCAT(COALESCE(pe.nombre,''), ' ', COALESCE(pe.paterno,''))) AS vendedor, " +
                "       p.nombre AS producto, " +
                "       (COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0)) AS unid, " +
                "       (dv.total / NULLIF(dv.unidades, 0)) AS pv_unit, " +
                "       lc.ultimo_costo AS costo_unit " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "JOIN producto p ON p.idproducto = dv.producto_idproducto " +
                "LEFT JOIN empleado e ON e.idempleado = v.empleado_idempleado " +
                "LEFT JOIN persona pe ON pe.idpersona = e.persona_idpersona " +
                "JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                "  WHERE dc.costounidad > 0 " +
                ") lc ON lc.producto_idproducto = dv.producto_idproducto " +
                "WHERE v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL 60 DAY) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  AND (COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0)) > 0 " +
                "  AND ((dv.total / NULLIF(dv.unidades, 0)) - lc.ultimo_costo) / NULLIF(dv.total / NULLIF(dv.unidades, 0), 0) * 100 < ? " +
                "ORDER BY ((dv.total / NULLIF(dv.unidades, 0)) - lc.ultimo_costo) ASC " +
                "LIMIT 50", margenMin);

        int bajoCostoCnt = 0;
        int margenBajoCnt = 0;
        List<AuditoriaFinancieraDto.AlertaMargenItem> alertasMargen = new ArrayList<>();
        for (Map<String, Object> r : margenRows) {
            int unid = toInt(r.get("unid"));
            double pv = round2(toDouble(r.get("pv_unit")));
            double cu = round2(toDouble(r.get("costo_unit")));
            double margenPct = pv > 0 ? round2(((pv - cu) / pv) * 100.0) : -100.0;
            double perdida = pv < cu ? round2((cu - pv) * unid) : 0.0;
            String sem;
            if (pv < cu) {
                sem = "ROJO";
                bajoCostoCnt++;
            } else {
                sem = "AMBAR";
                margenBajoCnt++;
            }
            alertasMargen.add(AuditoriaFinancieraDto.AlertaMargenItem.builder()
                    .idVenta(toLong(r.get("idventa")))
                    .comprobante(String.valueOf(r.get("comprobante")))
                    .fechaVenta(fmtDate(r.get("fechaventa")))
                    .vendedor(String.valueOf(r.get("vendedor")))
                    .producto(String.valueOf(r.get("producto")))
                    .unidades(unid)
                    .precioVentaUnitario(pv)
                    .costoCompraUnitario(cu)
                    .margenPct(margenPct)
                    .perdidaEstimada(perdida)
                    .semaforo(sem)
                    .build());
        }
        String semMargen = bajoCostoCnt > 0 ? "ROJO" : (margenBajoCnt > 0 ? "AMBAR" : "VERDE");

        // 3. Estado de comprobantes electrónicos (FACTURA / BOLETA)
        Map<String, Object> sunatCounts = jdbcTemplate.queryForMap(
                "SELECT " +
                "  COALESCE(SUM(CASE WHEN estado_sunat = 'ACEPTADO' THEN 1 ELSE 0 END), 0) AS aceptados, " +
                "  COALESCE(SUM(CASE WHEN estado_sunat = 'PENDIENTE' THEN 1 ELSE 0 END), 0) AS pendientes, " +
                "  COALESCE(SUM(CASE WHEN estado_sunat = 'RECHAZADO' THEN 1 ELSE 0 END), 0) AS rechazados " +
                "FROM venta " +
                "WHERE tipocomprobante_idtipocomprobante IN (1, 2)");

        int aceptados = toInt(sunatCounts.get("aceptados"));
        int pendientes = toInt(sunatCounts.get("pendientes"));
        int rechazados = toInt(sunatCounts.get("rechazados"));
        String semComp = rechazados > 0 ? "ROJO" : (pendientes > 0 ? "AMBAR" : "VERDE");

        List<Map<String, Object>> compRows = jdbcTemplate.queryForList(
                "SELECT v.idventa, COALESCE(tc.nombrecomprobante, 'COMPROBANTE') AS tipo, " +
                "       CONCAT(COALESCE(v.serie,''), '-', COALESCE(v.correlativo,'')) AS comprobante, " +
                "       v.fechaventa, " +
                "       TRIM(CONCAT(COALESCE(p.nombre,''), ' ', COALESCE(p.paterno,''))) AS cliente, " +
                "       COALESCE(v.costoventa, 0) AS total, " +
                "       COALESCE(v.estado_sunat, 'ACEPTADO') AS estado_sunat, " +
                "       v.observacion_sunat " +
                "FROM venta v " +
                "LEFT JOIN tipocomprobante tc ON tc.idtipocomprobante = v.tipocomprobante_idtipocomprobante " +
                "LEFT JOIN cliente c ON c.idcliente = v.cliente_idcliente " +
                "LEFT JOIN persona p ON p.idpersona = c.persona_idpersona " +
                "WHERE v.tipocomprobante_idtipocomprobante IN (1, 2) " +
                "ORDER BY FIELD(COALESCE(v.estado_sunat, 'ACEPTADO'), 'RECHAZADO', 'PENDIENTE', 'ACEPTADO'), v.idventa DESC " +
                "LIMIT 40");

        List<AuditoriaFinancieraDto.ComprobanteAuditItem> compList = new ArrayList<>();
        for (Map<String, Object> r : compRows) {
            String est = String.valueOf(r.get("estado_sunat")).toUpperCase();
            String sem = "RECHAZADO".equals(est) ? "ROJO" : ("PENDIENTE".equals(est) ? "AMBAR" : "VERDE");
            compList.add(AuditoriaFinancieraDto.ComprobanteAuditItem.builder()
                    .idVenta(toLong(r.get("idventa")))
                    .tipoComprobante(String.valueOf(r.get("tipo")))
                    .comprobante(String.valueOf(r.get("comprobante")))
                    .fechaVenta(fmtDateTime(r.get("fechaventa")))
                    .cliente(String.valueOf(r.get("cliente")))
                    .total(round2(toDouble(r.get("total"))))
                    .estadoSunat(est)
                    .observacionSunat(r.get("observacion_sunat") != null ? String.valueOf(r.get("observacion_sunat")) : "")
                    .semaforo(sem)
                    .build());
        }

        return AuditoriaFinancieraDto.builder()
                .margenMinimoUmbral(margenMin)
                .totalPorCobrar(round2(totalPorCobrar))
                .creditosActivosCount(creditos.size())
                .montoAlDia(round2(montoAlDia))
                .monto1a15Dias(round2(monto1a15))
                .monto16a30Dias(round2(monto16a30))
                .montoMas30Dias(round2(montoMas30))
                .semaforoCreditos(semCred)
                .cuentasPorCobrar(creditos)
                .ventasBajoCostoCount(bajoCostoCnt)
                .ventasMargenBajoCount(margenBajoCnt)
                .semaforoMargen(semMargen)
                .alertasMargen(alertasMargen)
                .comprobantesAceptados(aceptados)
                .comprobantesPendientes(pendientes)
                .comprobantesRechazados(rechazados)
                .semaforoComprobantes(semComp)
                .comprobantesElectronicos(compList)
                .build();
    }

    @Transactional
    public BaseResponse registrarAbonoCredito(Long idVenta, Double monto) {
        if (monto == null || monto <= 0) {
            return BaseResponse.builder().status(400).code("400").message("El monto de abono debe ser mayor a 0").build();
        }
        Venta v = ventaRepo.findById(idVenta)
                .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada: " + idVenta));
        double saldoActual = v.getSaldoPendiente() != null ? v.getSaldoPendiente() : 0.0;
        double nuevoSaldo = Math.max(0.0, round2(saldoActual - monto));
        v.setSaldoPendiente(nuevoSaldo);
        if (nuevoSaldo == 0.0) {
            v.setCondicionPago("CONTADO");
        }
        ventaRepo.save(v);
        return BaseResponse.builder()
                .status(200)
                .code("200")
                .idVenta(idVenta)
                .message(String.format("Abono registrado. Nuevo saldo pendiente: S/ %.2f", nuevoSaldo))
                .build();
    }

    @Transactional
    public BaseResponse actualizarEstadoComprobante(Long idVenta, ReportesActionsDto.ResolverComprobanteRequestDto req) {
        Venta v = ventaRepo.findById(idVenta)
                .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada: " + idVenta));
        String nuevoEstado = req.getEstadoSunat() != null ? req.getEstadoSunat().trim().toUpperCase() : "ACEPTADO";
        v.setEstadoSunat(nuevoEstado);
        v.setObservacionSunat(req.getObservacion());
        ventaRepo.save(v);
        return BaseResponse.builder()
                .status(200)
                .code("200")
                .idVenta(idVenta)
                .message("Estado del comprobante actualizado a " + nuevoEstado)
                .build();
    }

    // =========================================================================
    // HELPERS
    // =========================================================================
    private int contarTopSellersEnQuiebre(int diasCritico) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ( " +
                "  SELECT p.idproducto, COALESCE(p.stock, 0) AS stk, " +
                "         SUM(GREATEST(COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0), 0)) AS vend30 " +
                "  FROM detalleventa dv " +
                "  JOIN venta v ON v.idventa = dv.venta_idventa " +
                "  JOIN producto p ON p.idproducto = dv.producto_idproducto " +
                "  WHERE v.fechaventa >= DATE_SUB(CURRENT_DATE, INTERVAL 30 DAY) " +
                "    AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  GROUP BY p.idproducto, p.stock " +
                "  HAVING vend30 > 0 " +
                "  ORDER BY vend30 DESC LIMIT 20 " +
                ") top20 " +
                "WHERE (top20.stk / (top20.vend30 / 30.0)) < ?", Integer.class, diasCritico);
        return cnt != null ? cnt : 0;
    }

    private Map<Long, double[]> obtenerMargenYDescuentoPorEmpleadoMes() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT v.empleado_idempleado AS id_emp, " +
                "       COALESCE(SUM(dv.total), 0) AS venta_dv, " +
                "       COALESCE(SUM((COALESCE(dv.unidades, 0) - COALESCE(dv.unidades_devueltas, 0)) * COALESCE(lc.ultimo_costo, dv.costounidad * 0.7)), 0) AS costo_dv, " +
                "       COALESCE(SUM(COALESCE(dv.descuentounidad, 0) * COALESCE(dv.unidades, 0)), 0) AS desc_dv " +
                "FROM detalleventa dv " +
                "JOIN venta v ON v.idventa = dv.venta_idventa " +
                "LEFT JOIN ( " +
                "  SELECT dc.producto_idproducto, dc.costounidad AS ultimo_costo " +
                "  FROM detallecompra dc " +
                "  JOIN (SELECT producto_idproducto, MAX(iddetallecompra) AS max_id FROM detallecompra GROUP BY producto_idproducto) mx " +
                "    ON mx.max_id = dc.iddetallecompra " +
                ") lc ON lc.producto_idproducto = dv.producto_idproducto " +
                "WHERE YEAR(v.fechaventa) = YEAR(CURRENT_DATE) AND MONTH(v.fechaventa) = MONTH(CURRENT_DATE) " +
                "  AND (v.estado_venta IS NULL OR v.estado_venta <> 'EXTORNADO') " +
                "  AND v.empleado_idempleado IS NOT NULL " +
                "GROUP BY v.empleado_idempleado");
        Map<Long, double[]> map = new HashMap<>();
        for (Map<String, Object> r : rows) {
            Long idEmp = toLong(r.get("id_emp"));
            double venta = toDouble(r.get("venta_dv"));
            double costo = toDouble(r.get("costo_dv"));
            double desc = toDouble(r.get("desc_dv"));
            double margenPct = venta > 0 ? ((venta - costo) / venta) * 100.0 : 0.0;
            map.put(idEmp, new double[]{margenPct, desc});
        }
        return map;
    }

    public String evaluarSemaforoMargen(double margenPct, double umbralMinimo) {
        if (margenPct < umbralMinimo) return "ROJO";
        if (margenPct < umbralMinimo + 10.0) return "AMBAR";
        return "VERDE";
    }

    private double round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private double toDouble(Object o) {
        return o instanceof Number ? ((Number) o).doubleValue() : 0.0;
    }

    private int toInt(Object o) {
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }

    private long toLongVal(Object o) {
        return o instanceof Number ? ((Number) o).longValue() : 0L;
    }

    private Long toLong(Object o) {
        return o instanceof Number ? ((Number) o).longValue() : null;
    }

    private String fmtDate(Object o) {
        if (o == null) return "-";
        String s = o.toString();
        return s.length() >= 10 ? s.substring(0, 10) : s;
    }

    private String fmtDateTime(Object o) {
        if (o == null) return "-";
        String s = o.toString().replace('T', ' ');
        return s.length() >= 16 ? s.substring(0, 16) : s;
    }
}
