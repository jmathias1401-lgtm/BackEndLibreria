package newfarma.reportes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PulsoEjecutivoDto {
    // 1. Ventas Netas vs Meta Diaria & Semana Pasada
    private Double ventasNetasHoy;
    private Integer cantidadVentasHoy;
    private Double metaDiaria;
    private Double cumplimientoMetaPct;
    private Double ventasMismoDiaSemanaPasada;
    private Double variacionSemanalPct;
    private String semaforoVentas;

    // 2. Margen de Ganancia Real (Utilidad Bruta)
    private Double costoRealHoy;
    private Double utilidadBrutaHoy;
    private Double margenRealHoyPct;
    private Double ventaNetaMes;
    private Double costoRealMes;
    private Double utilidadBrutaMes;
    private Double margenRealMesPct;
    private Double coberturaCostoRealPct;
    private String semaforoMargen;

    // 3. Desglose por Medio de Pago (solo Contado / ingresado a caja)
    private Double efectivoHoy;
    private Double digitalHoy;
    private Double efectivoPct;
    private Double digitalPct;
    private Double creditoHoyMonto;
    private Integer creditoHoyCantidad;
    private Double facturadoTotalHoy;
    private List<MetodoPagoItem> desglosePagosHoy;

    // 4. Alertas de Anulaciones y Descuentos
    private Integer anulacionesHoyCantidad;
    private Double anulacionesHoyMonto;
    private Integer descuentosHoyCantidad;
    private Double descuentosHoyMonto;
    private String semaforoAnulaciones;

    // Semáforo Global & Resumen de Alertas Cruzadas
    private String semaforoGlobal; // VERDE, AMBAR, ROJO
    private Integer topSellersEnQuiebre;
    private Integer comprobantesRechazados;
    private Integer comprobantesPendientes;
    private Integer ventasBajoCostoMes;
    private Integer cotizacionesPendientes48h;
    private Integer creditosVencidos;

    private List<MatrizDecisionItem> matrizDecision;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MetodoPagoItem {
        private String metodo;
        private Integer cantidad;
        private Double monto;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MatrizDecisionItem {
        private String indicador;
        private String frecuencia;
        private String riesgo;
        private String decision;
        private String semaforo;
        private String valorActual;
        private String ruta;
    }
}
