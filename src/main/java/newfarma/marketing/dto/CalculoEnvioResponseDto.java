package newfarma.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CalculoEnvioResponseDto {
    private boolean encontrada;
    private Long idzona;
    private String codigoPostal;
    private String ciudad;
    private String departamento;
    private Double tarifaBase;
    private Double costoEnvio;
    private boolean envioGratis;
    private Double envioGratisDesde;
    private Double montoFaltanteEnvioGratis;
    private Integer diasMin;
    private Integer diasMax;
    private String fechaEntregaEstimada;
    private String etiquetaTiempo;
}
