package newfarma.venta.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO de solicitud para procesar el extorno o devolución total/parcial de una venta.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ExtornoRequestDto {

    @NotNull(message = "El motivo del extorno es obligatorio")
    @NotBlank(message = "El motivo del extorno no puede estar vacío")
    private String motivo;

    private String usuario;

    @NotEmpty(message = "Debe seleccionar al menos un producto para devolver")
    @Valid
    private List<ExtornoItemDto> items;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ExtornoItemDto {
        @NotNull(message = "El ID del detalle de venta es obligatorio")
        private Long idDetalleVenta;

        @NotNull(message = "La cantidad a devolver es obligatoria")
        @Min(value = 1, message = "La cantidad a devolver debe ser al menos 1")
        private Integer cantidadDevolver;
    }
}
