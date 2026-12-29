package newfarma.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BusquedaLogRequestDto {
    private String termino;
    private String filtrosJson;
    private Integer resultadosCount;
    private String origen;
}
