package newfarma.cotizacion;

import newfarma.model.DetalleCotizacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DetalleCotizacionRepositoryJPA extends JpaRepository<DetalleCotizacion, Long> {
}
