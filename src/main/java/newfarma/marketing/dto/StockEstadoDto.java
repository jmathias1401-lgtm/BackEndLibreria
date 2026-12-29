package newfarma.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StockEstadoDto {
    private Long idproducto;
    private String nombre;
    private Integer stock;
    private String estadoStock; // DISPONIBLE, ULTIMAS_UNIDADES, AGOTADO
}
