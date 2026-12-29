package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "zona_envio")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ZonaEnvio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idzona;

    @Column(name = "codigo_postal", nullable = false, length = 20)
    private String codigoPostal;

    @Column(nullable = false, length = 120)
    private String ciudad;

    @Column(nullable = false, length = 100)
    private String departamento;

    @Column(nullable = false)
    private Double tarifa;

    @Column(name = "dias_min", nullable = false)
    private Integer diasMin;

    @Column(name = "dias_max", nullable = false)
    private Integer diasMax;

    @Column(name = "envio_gratis_desde", nullable = false)
    private Double envioGratisDesde;

    @Column(nullable = false)
    private Boolean activo;
}
