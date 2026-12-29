package newfarma.marketing;

import newfarma.model.BusquedaLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BusquedaLogRepositoryJPA extends JpaRepository<BusquedaLog, Long> {

    @Query(value = "SELECT UPPER(TRIM(termino)) as term, COUNT(*) as intentos, MAX(fecha) as ultima_fecha " +
            "FROM busqueda_log " +
            "WHERE resultados_count = 0 AND TRIM(termino) <> '' " +
            "GROUP BY UPPER(TRIM(termino)) " +
            "ORDER BY intentos DESC, ultima_fecha DESC " +
            "LIMIT 10", nativeQuery = true)
    List<Object[]> findTopZeroResultsTerms();

    @Query(value = "SELECT UPPER(TRIM(termino)) as term, COUNT(*) as intentos, AVG(resultados_count) as avg_res " +
            "FROM busqueda_log " +
            "WHERE TRIM(termino) <> '' " +
            "GROUP BY UPPER(TRIM(termino)) " +
            "ORDER BY intentos DESC " +
            "LIMIT 10", nativeQuery = true)
    List<Object[]> findTopSearchedTerms();

    @Query(value = "SELECT COUNT(*), COALESCE(SUM(CASE WHEN resultados_count = 0 THEN 1 ELSE 0 END), 0) FROM busqueda_log", nativeQuery = true)
    List<Object[]> getSearchTotals();
}
