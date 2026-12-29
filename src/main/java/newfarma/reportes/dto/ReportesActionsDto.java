package newfarma.reportes.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

public class ReportesActionsDto {

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActualizarMetaRequestDto {
        private Double metaDiaria;
        private Double margenMinimoAlerta;
        private Integer diasStockoutCritico;
        private Integer diasStockoutAmbar;
        private Integer diasStockMuerto;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RegistrarAbonoRequestDto {
        private Double monto;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ResolverComprobanteRequestDto {
        private String estadoSunat;
        private String observacion;
    }
}
