package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name="venta")
@Data
@EqualsAndHashCode(callSuper = false)
@AllArgsConstructor
@NoArgsConstructor
public class Venta extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idventa;
    private String serie;
    private String correlativo;
    private Date fechaventa;
    private Double igv;
    private Double subtotal;
    private Double costoventa;

    @ManyToOne
    @JoinColumn(name = "cliente_idcliente")
    private Cliente cliente;

    @ManyToOne
    @JoinColumn(name = "empleado_idempleado")
    private Empleado empleado;

    @ManyToOne
    @JoinColumn(name = "tipocomprobante_idtipocomprobante")
    private TipoComprobante tipoComprobante;

    @Column(name = "estado_venta")
    private String estadoVenta = "COMPLETADA";

    @Column(name = "monto_extornado")
    private Double montoExtornado = 0.0;

    @Column(name = "motivo_extorno")
    private String motivoExtorno;

    @Column(name = "fecha_extorno")
    private Date fechaExtorno;

    @Column(name = "usuario_extorno")
    private String usuarioExtorno;

    @Column(name = "metodo_pago")
    private String metodoPago = "EFECTIVO";

    @Column(name = "condicion_pago")
    private String condicionPago = "CONTADO";

    @Column(name = "fecha_vencimiento_pago")
    private Date fechaVencimientoPago;

    @Column(name = "saldo_pendiente")
    private Double saldoPendiente = 0.0;

    @Column(name = "estado_sunat")
    private String estadoSunat = "ACEPTADO";

    @Column(name = "observacion_sunat")
    private String observacionSunat;

}
