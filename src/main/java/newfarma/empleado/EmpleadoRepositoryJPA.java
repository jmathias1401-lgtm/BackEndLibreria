package newfarma.empleado;

import newfarma.model.Empleado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface EmpleadoRepositoryJPA extends JpaRepository<Empleado, Long> {
    public boolean existsEmpleadoByIdempleado(Long id);

    @Query("SELECT e FROM Empleado e WHERE e.usuario.idusuario = :idusuario")
    Optional<Empleado> findByUsuarioId(Long idusuario);
}