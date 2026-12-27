package newfarma.cotizacion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import newfarma.cotizacion.dto.CotizacionRequestDto;
import newfarma.model.Cotizacion;
import newfarma.utils.BaseResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("api/cotizacion")
@Tag(name = "Cotizaciones", description = "Gestión de cotizaciones de productos para clientes")
public class CotizacionController {

    private final CotizacionService cotizacionService;

    public CotizacionController(CotizacionService cotizacionService) {
        this.cotizacionService = cotizacionService;
    }

    @Operation(summary = "Listar cotizaciones", description = "Obtiene todas las cotizaciones o filtra por estado")
    @GetMapping
    public ResponseEntity<List<Cotizacion>> listar(@RequestParam(required = false) String estado) {
        return new ResponseEntity<>(cotizacionService.listar(estado), HttpStatus.OK);
    }

    @Operation(summary = "Obtener cotización por ID")
    @GetMapping("/{id}")
    public ResponseEntity<Cotizacion> obtenerPorId(@PathVariable Long id) {
        return new ResponseEntity<>(cotizacionService.obtenerPorId(id), HttpStatus.OK);
    }

    @Operation(summary = "Guardar o actualizar cotización")
    @PostMapping
    public ResponseEntity<BaseResponse> guardar(@RequestBody CotizacionRequestDto dto) {
        return new ResponseEntity<>(cotizacionService.guardar(dto), HttpStatus.OK);
    }

    @Operation(summary = "Cambiar estado de cotización")
    @PatchMapping("/{id}/estado")
    public ResponseEntity<BaseResponse> cambiarEstado(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String estado = body.get("estado");
        return new ResponseEntity<>(cotizacionService.cambiarEstado(id, estado), HttpStatus.OK);
    }

    @Operation(summary = "Eliminar cotización")
    @DeleteMapping("/{id}")
    public ResponseEntity<BaseResponse> eliminar(@PathVariable Long id) {
        return new ResponseEntity<>(cotizacionService.eliminar(id), HttpStatus.OK);
    }
}
