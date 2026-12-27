package newfarma.cotizacion.dto;

import lombok.Data;

@Data
public class DetalleCotizacionRequestDto {
    private Long productoId;
    private Integer unidades;
    private Double costounidad;
    private Double descuentounidad;
    private Double subtotal;
    private Double total;
}
