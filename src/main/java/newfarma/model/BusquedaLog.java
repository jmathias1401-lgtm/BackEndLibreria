package newfarma.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "busqueda_log")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BusquedaLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idbusqueda;

    @Column(nullable = false, length = 200)
    private String termino;

    @Column(name = "filtros_json", length = 500)
    private String filtrosJson;

    @Column(name = "resultados_count", nullable = false)
    private Integer resultadosCount;

    @Column(length = 50)
    private String origen;

    @Column(nullable = false)
    private LocalDateTime fecha;
}
