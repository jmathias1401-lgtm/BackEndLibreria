package newfarma.cotizacion.dto;

import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class CotizacionRequestDto {
    private Long idcotizacion;
    private String serie;
    private String correlativo;
    private Date fechaEmision;
    private Date fechaVencimiento;
    private Double subtotal;
    private Double descuento;
    private Double igv;
    private Double total;
    private String observaciones;
    private String estadoCotizacion;
    private Long clienteId;
    private Long empleadoId;
    private List<DetalleCotizacionRequestDto> detalles;
}
