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
public class AuditoriaFinancieraDto {
    private Double margenMinimoUmbral;

    // 1. Cuentas por Cobrar / Créditos Vencidos
    private Double totalPorCobrar;
    private Integer creditosActivosCount;
    private Double montoAlDia;
    private Double monto1a15Dias;
    private Double monto16a30Dias;
    private Double montoMas30Dias;
    private String semaforoCreditos;
    private List<CreditoPendienteItem> cuentasPorCobrar;

    // 2. Venta bajo Costo o Margen Mínimo
    private Integer ventasBajoCostoCount;
    private Integer ventasMargenBajoCount;
    private String semaforoMargen;
    private List<AlertaMargenItem> alertasMargen;

    // 3. Estado de Comprobantes Electrónicos
    private Integer comprobantesAceptados;
    private Integer comprobantesPendientes;
    private Integer comprobantesRechazados;
    private String semaforoComprobantes;
    private List<ComprobanteAuditItem> comprobantesElectronicos;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CreditoPendienteItem {
        private Long idVenta;
        private String comprobante;
        private String cliente;
        private String documento;
        private String fechaVenta;
        private String fechaVencimiento;
        private Integer diasAtraso;
        private String rangoAntiguedad;
        private Double totalVenta;
        private Double saldoPendiente;
        private String semaforo;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AlertaMargenItem {
        private Long idVenta;
        private String comprobante;
        private String fechaVenta;
        private String vendedor;
        private String producto;
        private Integer unidades;
        private Double precioVentaUnitario;
        private Double costoCompraUnitario;
        private Double margenPct;
        private Double perdidaEstimada;
        private String semaforo;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ComprobanteAuditItem {
        private Long idVenta;
        private String tipoComprobante;
        private String comprobante;
        private String fechaVenta;
        private String cliente;
        private Double total;
        private String estadoSunat;
        private String observacionSunat;
        private String semaforo;
    }
}
