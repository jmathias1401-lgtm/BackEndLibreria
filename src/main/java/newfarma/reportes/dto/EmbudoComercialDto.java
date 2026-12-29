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
public class EmbudoComercialDto {
    // 1. Conversión de Cotizaciones
    private Integer totalCotizaciones;
    private Integer cotizacionesConvertidas;
    private Integer cotizacionesAprobadas;
    private Integer cotizacionesPendientes;
    private Integer cotizacionesRechazadas;
    private Integer cotizacionesVencidas;
    private Integer cotizacionesPendientesMas48h;
    private Double tasaConversionPct;
    private String semaforoCotizaciones;

    // 2. Búsquedas sin Resultados (Zero-Results Web)
    private Long totalBusquedasWeb;
    private Long totalZeroResultsWeb;
    private Double tasaZeroResultsPct;
    private List<ZeroResultItem> topZeroResults;

    // 3. Ticket Promedio (AOV) & Unidades por Ticket
    private Double ticketPromedioHoy;
    private Double unidadesPorTicketHoy;
    private Double ticketPromedioMes;
    private Double unidadesPorTicketMes;
    private Double ticketPromedioSemanaActual;
    private Double ticketPromedioSemanaAnterior;
    private String semaforoAov;

    // 4. Desempeño por Vendedor
    private List<VendedorEmbudoItem> desempenoVendedores;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ZeroResultItem {
        private String termino;
        private Long intentos;
        private String ultimaFecha;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class VendedorEmbudoItem {
        private Long idEmpleado;
        private String vendedor;
        private Integer ventasCerradasMes;
        private Double montoVendidoMes;
        private Double margenPromedioPct;
        private Double descuentosAplicadosMes;
        private Integer cotizacionesPendientes;
        private String semaforo;
    }
}
