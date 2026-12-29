package newfarma.reportes;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import newfarma.model.ConfiguracionMeta;
import newfarma.reportes.dto.*;
import newfarma.utils.BaseResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("api/reportes-gerenciales")
@Tag(name = "Reportes Gerenciales", description = "Pulso ejecutivo en tiempo real, riesgo de inventario, embudo comercial y auditoría financiera")
public class ReportesGerencialesController {

    private final ReportesGerencialesService service;

    public ReportesGerencialesController(ReportesGerencialesService service) {
        this.service = service;
    }

    @Operation(summary = "Pulso ejecutivo del día")
    @GetMapping("/pulso-ejecutivo")
    public ResponseEntity<PulsoEjecutivoDto> pulsoEjecutivo() {
        return ResponseEntity.ok(service.obtenerPulsoEjecutivo());
    }

    @Operation(summary = "Riesgo de inventario (stockout vs dead stock)")
    @GetMapping("/riesgo-inventario")
    public ResponseEntity<RiesgoInventarioDto> riesgoInventario(
            @RequestParam(required = false, defaultValue = "90") Integer diasDeadStock) {
        return ResponseEntity.ok(service.obtenerRiesgoInventario(diasDeadStock));
    }

    @Operation(summary = "Embudo comercial y rendimiento por vendedor")
    @GetMapping("/embudo-comercial")
    public ResponseEntity<EmbudoComercialDto> embudoComercial() {
        return ResponseEntity.ok(service.obtenerEmbudoComercial());
    }

    @Operation(summary = "Auditoría financiera, créditos vencidos y comprobantes electrónicos")
    @GetMapping("/auditoria-financiera")
    public ResponseEntity<AuditoriaFinancieraDto> auditoriaFinanciera() {
        return ResponseEntity.ok(service.obtenerAuditoriaFinanciera());
    }

    @Operation(summary = "Obtener configuración de metas y umbrales de semáforo")
    @GetMapping("/configuracion")
    public ResponseEntity<ConfiguracionMeta> obtenerConfiguracion() {
        return ResponseEntity.ok(service.obtenerConfiguracion());
    }

    @Operation(summary = "Actualizar configuración de metas y umbrales")
    @PutMapping("/configuracion")
    public ResponseEntity<ConfiguracionMeta> actualizarConfiguracion(
            @RequestBody ReportesActionsDto.ActualizarMetaRequestDto request) {
        return ResponseEntity.ok(service.actualizarConfiguracion(request));
    }

    @Operation(summary = "Registrar abono a una venta al crédito")
    @PostMapping("/creditos/{idVenta}/abonar")
    public ResponseEntity<BaseResponse> abonarCredito(
            @PathVariable Long idVenta,
            @RequestBody ReportesActionsDto.RegistrarAbonoRequestDto request) {
        return ResponseEntity.ok(service.registrarAbonoCredito(idVenta, request.getMonto()));
    }

    @Operation(summary = "Actualizar estado de comprobante electrónico")
    @PutMapping("/comprobantes/{idVenta}/estado")
    public ResponseEntity<BaseResponse> actualizarEstadoComprobante(
            @PathVariable Long idVenta,
            @RequestBody ReportesActionsDto.ResolverComprobanteRequestDto request) {
        return ResponseEntity.ok(service.actualizarEstadoComprobante(idVenta, request));
    }
}
