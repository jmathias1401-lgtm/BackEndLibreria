package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name = "configuracion_meta")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ConfiguracionMeta {
    @Id
    private Long id;

    @Column(name = "meta_diaria", nullable = false)
    private Double metaDiaria = 1500.0;

    @Column(name = "margen_minimo_alerta", nullable = false)
    private Double margenMinimoAlerta = 10.0;

    @Column(name = "dias_stockout_critico", nullable = false)
    private Integer diasStockoutCritico = 7;

    @Column(name = "dias_stockout_ambar", nullable = false)
    private Integer diasStockoutAmbar = 10;

    @Column(name = "dias_stock_muerto", nullable = false)
    private Integer diasStockMuerto = 90;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "updated_at")
    private Date updatedAt;
}
