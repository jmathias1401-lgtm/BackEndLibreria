package newfarma.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "detallecotizacion")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DetalleCotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long iddetallecotizacion;

    private Integer unidades;
    private Double costounidad;
    private Double descuentounidad;
    private Double subtotal;
    private Double total;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "cotizacion_idcotizacion")
    private Cotizacion cotizacion;

    @ManyToOne
    @JoinColumn(name = "producto_idproducto")
    private Producto producto;
}
