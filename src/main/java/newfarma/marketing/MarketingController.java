package newfarma.marketing;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import newfarma.marketing.dto.*;
import newfarma.model.Producto;
import newfarma.model.ZonaEnvio;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("api/marketing")
@Tag(name = "Marketing y Conversión", description = "Buscador predictivo, Zero-Results, recomendaciones cruzadas y calculadora de envíos")
public class MarketingController {

    private final MarketingService marketingService;

    public MarketingController(MarketingService marketingService) {
        this.marketingService = marketingService;
    }

    @Operation(summary = "Sugerencias predictivas", description = "Retorna marcas y productos coincidentes mientras el usuario escribe")
    @GetMapping("/sugerencias")
    public ResponseEntity<SugerenciasResponseDto> sugerencias(@RequestParam(defaultValue = "") String q) {
        return ResponseEntity.ok(marketingService.obtenerSugerencias(q));
    }

    @Operation(summary = "Registrar búsqueda (Zero-Results / Analytics)", description = "Guarda términos buscados de forma asíncrona sin bloquear la tienda")
    @PostMapping("/busqueda-log")
    public ResponseEntity<Map<String, Boolean>> registrarBusqueda(@RequestBody BusquedaLogRequestDto request) {
        marketingService.registrarBusquedaAsync(request);
        return ResponseEntity.accepted().body(Map.of("accepted", true));
    }

    @Operation(summary = "Recomendaciones cruzadas", description = "Retorna productos frecuentemente comprados juntos desde la tabla precalculada")
    @GetMapping("/recomendaciones")
    public ResponseEntity<List<Producto>> recomendaciones(
            @RequestParam(required = false, defaultValue = "") String productIds,
            @RequestParam(required = false, defaultValue = "6") int limit) {
        List<Long> ids = parseIdList(productIds);
        return ResponseEntity.ok(marketingService.obtenerRecomendaciones(ids, limit));
    }

    @Operation(summary = "Recalcular matriz de recomendaciones", description = "Recalcula las co-ocurrencias históricas de ventas")
    @PostMapping("/recomendaciones/recalcular")
    public ResponseEntity<Map<String, Object>> recalcularRecomendaciones() {
        int pares = marketingService.recalcularRecomendaciones();
        return ResponseEntity.ok(Map.of("status", 200, "paresGenerados", pares));
    }

    @Operation(summary = "Listar zonas de envío activas")
    @GetMapping("/zonas-envio")
    public ResponseEntity<List<ZonaEnvio>> zonasEnvio() {
        return ResponseEntity.ok(marketingService.listarZonasActivas());
    }

    @Operation(summary = "Calcular tarifa y fecha de entrega", description = "Calcula el envío según ciudad o código postal y registra la consulta de forma asíncrona")
    @GetMapping("/tracking-entrega")
    public ResponseEntity<CalculoEnvioResponseDto> trackingEntrega(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "0") Double subtotal,
            @RequestParam(required = false, defaultValue = "false") boolean registrar) {
        CalculoEnvioResponseDto resp = marketingService.calcularEnvio(query, subtotal);
        if (registrar && query != null && !query.trim().isEmpty()) {
            marketingService.registrarConsultaEnvioAsync(query, resp.getIdzona(), subtotal, resp.getCostoEnvio());
        }
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Verificar stock en tiempo real", description = "Retorna el estado de disponibilidad actual de los productos del carrito")
    @GetMapping("/stock-estado")
    public ResponseEntity<List<StockEstadoDto>> stockEstado(
            @RequestParam(required = false, defaultValue = "") String productIds) {
        return ResponseEntity.ok(marketingService.verificarStockProductos(parseIdList(productIds)));
    }

    @Operation(summary = "Resumen de KPIs de Marketing", description = "Consolida Zero-Results, búsquedas frecuentes y consultas de envío para el Dashboard")
    @GetMapping("/kpis")
    public ResponseEntity<MarketingKpiResponseDto> getKpis() {
        return ResponseEntity.ok(marketingService.obtenerKpisMarketing());
    }

    private List<Long> parseIdList(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Long.parseLong(s);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(id -> id != null && id > 0)
                .distinct()
                .collect(Collectors.toList());
    }
}
