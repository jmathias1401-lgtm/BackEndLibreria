package newfarma.venta;

import newfarma.model.Venta;
import newfarma.venta.dto.DashboardKpiResponse;
import newfarma.venta.dto.ExtornoRequestDto;
import newfarma.venta.dto.VentaListRequest;
import newfarma.venta.dto.VentaListResponse;
import newfarma.venta.dto.VentaRequestDto;
import newfarma.utils.BaseResponse;

public interface VentaServiceI {
    VentaListResponse list(VentaListRequest params);

    BaseResponse save(VentaRequestDto ventaDto);

    BaseResponse save(Venta venta);

    BaseResponse eliminar(Long id);

    BaseResponse extornar(Long idVenta, ExtornoRequestDto request);

    DashboardKpiResponse getDashboardKpis();

    java.util.List<newfarma.venta.dto.EmpleadoRendimientoDto> getRendimientoEmpleados();
}
