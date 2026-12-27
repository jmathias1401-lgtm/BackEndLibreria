package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "cotizacion")
@Data
@EqualsAndHashCode(callSuper = false)
@AllArgsConstructor
@NoArgsConstructor
public class Cotizacion extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idcotizacion;

    private String serie;
    private String correlativo;

    @Temporal(TemporalType.TIMESTAMP)
    private Date fechaEmision;

    @Temporal(TemporalType.TIMESTAMP)
    private Date fechaVencimiento;

    private Double subtotal;
    private Double descuento;
    private Double igv;
    private Double total;

    @Column(length = 500)
    private String observaciones;

    @Column(name = "estado_cotizacion")
    private String estadoCotizacion = "PENDIENTE"; // PENDIENTE, APROBADA, RECHAZADA, VENCIDA, CONVERTIDA

    @ManyToOne
    @JoinColumn(name = "cliente_idcliente")
    private Cliente cliente;

    @ManyToOne
    @JoinColumn(name = "empleado_idempleado")
    private Empleado empleado;

    @OneToMany(mappedBy = "cotizacion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleCotizacion> detalles = new ArrayList<>();
}
