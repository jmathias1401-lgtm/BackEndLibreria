package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "envio_consulta_log")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class EnvioConsultaLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idconsulta;

    @Column(name = "termino_zona", nullable = false, length = 120)
    private String terminoZona;

    @Column(name = "zona_id")
    private Long zonaId;

    @Column(name = "subtotal_carrito")
    private Double subtotalCarrito;

    @Column(name = "costo_envio_calculado")
    private Double costoEnvioCalculado;

    @Column(nullable = false)
    private LocalDateTime fecha;
}
