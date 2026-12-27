package newfarma.cotizacion;

import newfarma.model.Cotizacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CotizacionRepositoryJPA extends JpaRepository<Cotizacion, Long> {
    List<Cotizacion> findAllByOrderByIdcotizacionDesc();
    List<Cotizacion> findByEstadoCotizacionOrderByIdcotizacionDesc(String estadoCotizacion);
}
