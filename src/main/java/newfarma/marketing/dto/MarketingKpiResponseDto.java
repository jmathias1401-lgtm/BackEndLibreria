package newfarma.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MarketingKpiResponseDto {
    private Long totalBusquedas;
    private Long totalZeroResults;
    private Double tasaZeroResults;
    private Long productosConRecomendacion;
    private List<TerminoBuscadoDto> topZeroResults;
    private List<TerminoBuscadoDto> topBuscados;
    private List<ZonaConsultadaDto> topZonasEnvio;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TerminoBuscadoDto {
        private String termino;
        private Long intentos;
        private String ultimaFecha;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ZonaConsultadaDto {
        private String zona;
        private Long consultas;
        private Double costoPromedio;
    }
}
