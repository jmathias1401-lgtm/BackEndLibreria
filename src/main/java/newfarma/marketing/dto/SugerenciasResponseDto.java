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
public class SugerenciasResponseDto {
    private List<String> marcas;
    private List<ProductoSugeridoDto> productos;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ProductoSugeridoDto {
        private Long idproducto;
        private String nombre;
        private String marca;
        private String presentacion;
        private Double precio;
        private Integer stock;
        private String imagenPath;
    }
}
