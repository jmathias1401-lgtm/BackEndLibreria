package newfarma.marketing;

import newfarma.model.ZonaEnvio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ZonaEnvioRepositoryJPA extends JpaRepository<ZonaEnvio, Long> {

    List<ZonaEnvio> findByActivoTrueOrderByTarifaAscCiudadAsc();

    @Query("SELECT z FROM ZonaEnvio z WHERE z.activo = true AND " +
            "(LOWER(z.codigoPostal) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(z.ciudad) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(z.departamento) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "ORDER BY z.tarifa ASC")
    List<ZonaEnvio> searchByQuery(@Param("q") String q);
}
