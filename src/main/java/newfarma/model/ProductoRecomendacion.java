package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "producto_recomendacion")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProductoRecomendacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idrecomendacion;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "recomendado_id", nullable = false)
    private Long recomendadoId;

    @Column(nullable = false)
    private Integer score;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
