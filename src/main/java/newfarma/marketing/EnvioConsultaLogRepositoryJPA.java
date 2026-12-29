package newfarma.marketing;

import newfarma.model.EnvioConsultaLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EnvioConsultaLogRepositoryJPA extends JpaRepository<EnvioConsultaLog, Long> {

    @Query(value = "SELECT UPPER(TRIM(termino_zona)) as zona, COUNT(*) as consultas, AVG(costo_envio_calculado) as costo_prom " +
            "FROM envio_consulta_log " +
            "GROUP BY UPPER(TRIM(termino_zona)) " +
            "ORDER BY consultas DESC " +
            "LIMIT 8", nativeQuery = true)
    List<Object[]> findTopShippingQueries();
}
