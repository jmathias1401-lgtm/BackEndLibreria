package newfarma.cotizacion;

import newfarma.cotizacion.dto.CotizacionRequestDto;
import newfarma.cotizacion.dto.DetalleCotizacionRequestDto;
import newfarma.model.Cliente;
import newfarma.model.Cotizacion;
import newfarma.model.DetalleCotizacion;
import newfarma.model.Empleado;
import newfarma.model.Producto;
import newfarma.utils.BaseResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
public class CotizacionService {

    private final CotizacionRepositoryJPA cotizacionRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public CotizacionService(CotizacionRepositoryJPA cotizacionRepository) {
        this.cotizacionRepository = cotizacionRepository;
    }

    public List<Cotizacion> listar(String estado) {
        if (estado != null && !estado.isBlank()) {
            return cotizacionRepository.findByEstadoCotizacionOrderByIdcotizacionDesc(estado);
        }
        return cotizacionRepository.findAllByOrderByIdcotizacionDesc();
    }

    public Cotizacion obtenerPorId(Long id) {
        return cotizacionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cotización no encontrada con ID: " + id));
    }

    @Transactional
    public BaseResponse guardar(CotizacionRequestDto dto) {
        Cotizacion cotizacion = dto.getIdcotizacion() != null
                ? cotizacionRepository.findById(dto.getIdcotizacion()).orElse(new Cotizacion())
                : new Cotizacion();

        cotizacion.setSerie(dto.getSerie() != null ? dto.getSerie() : "COT");
        cotizacion.setCorrelativo(dto.getCorrelativo());
        cotizacion.setFechaEmision(dto.getFechaEmision() != null ? dto.getFechaEmision() : new Date());
        cotizacion.setFechaVencimiento(dto.getFechaVencimiento());
        cotizacion.setSubtotal(dto.getSubtotal() != null ? dto.getSubtotal() : 0.0);
        cotizacion.setDescuento(dto.getDescuento() != null ? dto.getDescuento() : 0.0);
        cotizacion.setIgv(dto.getIgv() != null ? dto.getIgv() : 0.0);
        cotizacion.setTotal(dto.getTotal() != null ? dto.getTotal() : 0.0);
        cotizacion.setObservaciones(dto.getObservaciones());
        cotizacion.setEstadoCotizacion(dto.getEstadoCotizacion() != null ? dto.getEstadoCotizacion() : "PENDIENTE");

        if (dto.getClienteId() != null) {
            cotizacion.setCliente(entityManager.getReference(Cliente.class, dto.getClienteId()));
        } else {
            cotizacion.setCliente(null);
        }

        if (dto.getEmpleadoId() != null) {
            cotizacion.setEmpleado(entityManager.getReference(Empleado.class, dto.getEmpleadoId()));
        } else {
            cotizacion.setEmpleado(null);
        }

        cotizacion.getDetalles().clear();
        if (dto.getDetalles() != null) {
            List<DetalleCotizacion> nuevosDetalles = new ArrayList<>();
            for (DetalleCotizacionRequestDto d : dto.getDetalles()) {
                DetalleCotizacion det = new DetalleCotizacion();
                det.setCotizacion(cotizacion);
                if (d.getProductoId() != null) {
                    det.setProducto(entityManager.getReference(Producto.class, d.getProductoId()));
                }
                det.setUnidades(d.getUnidades());
                det.setCostounidad(d.getCostounidad());
                det.setDescuentounidad(d.getDescuentounidad() != null ? d.getDescuentounidad() : 0.0);
                det.setSubtotal(d.getSubtotal());
                det.setTotal(d.getTotal());
                nuevosDetalles.add(det);
            }
            cotizacion.getDetalles().addAll(nuevosDetalles);
        }

        Cotizacion guardada = cotizacionRepository.save(cotizacion);
        if (guardada.getCorrelativo() == null || guardada.getCorrelativo().isBlank()) {
            guardada.setCorrelativo(String.format("%06d", guardada.getIdcotizacion()));
            cotizacionRepository.save(guardada);
        }

        return BaseResponse.builder()
                .code("200")
                .status(200)
                .message("Cotización guardada exitosamente")
                .build();
    }

    @Transactional
    public BaseResponse cambiarEstado(Long id, String nuevoEstado) {
        Cotizacion cotizacion = obtenerPorId(id);
        cotizacion.setEstadoCotizacion(nuevoEstado);
        cotizacionRepository.save(cotizacion);

        return BaseResponse.builder()
                .code("200")
                .status(200)
                .message("Estado actualizado a " + nuevoEstado)
                .build();
    }

    @Transactional
    public BaseResponse eliminar(Long id) {
        Cotizacion cotizacion = obtenerPorId(id);
        cotizacionRepository.delete(cotizacion);

        return BaseResponse.builder()
                .code("200")
                .status(200)
                .message("Cotización eliminada exitosamente")
                .build();
    }
}
