package newfarma.venta;

import jakarta.persistence.EntityNotFoundException;
import newfarma.detalleventa.DetalleVentaRepositoryJPA;
import newfarma.kardex.KardexRepositoryJPA;
import newfarma.model.Kardex;
import newfarma.model.Producto;
import newfarma.model.Venta;
import newfarma.model.detalleventa;
import newfarma.productos.ProductoRepositoryJPA;
import newfarma.venta.dto.DashboardKpiResponse;
import newfarma.venta.dto.EmpleadoRendimientoDto;
import newfarma.venta.dto.ExtornoRequestDto;
import newfarma.venta.dto.VentaListRequest;
import newfarma.venta.dto.VentaListResponse;
import newfarma.venta.dto.VentaRequestDto;
import newfarma.utils.BaseResponse;
import newfarma.utils.PageableUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class VentaService implements VentaServiceI {
    private final ventaRepository repository;
    private final VentaRepositoryJPA ventaRepositoryJPA;
    private final ProductoRepositoryJPA productoRepositoryJPA;
    private final DetalleVentaRepositoryJPA detalleVentaRepositoryJPA;
    private final KardexRepositoryJPA kardexRepositoryJPA;

    public VentaService(VentaRepositoryJPA ventaRepositoryJPA,
                        ventaRepository repository,
                        ProductoRepositoryJPA productoRepositoryJPA,
                        DetalleVentaRepositoryJPA detalleVentaRepositoryJPA,
                        KardexRepositoryJPA kardexRepositoryJPA) {
        this.ventaRepositoryJPA = ventaRepositoryJPA;
        this.repository = repository;
        this.productoRepositoryJPA = productoRepositoryJPA;
        this.detalleVentaRepositoryJPA = detalleVentaRepositoryJPA;
        this.kardexRepositoryJPA = kardexRepositoryJPA;
    }

    @Override
    public VentaListResponse list(VentaListRequest params) {
        Pageable pageable = PageableUtils.createPageable(params.getPage(), params.getXpage());
        params.setPage(pageable.getPageNumber() + 1);
        params.setXpage(pageable.getPageSize());
        params.setOffset((int) pageable.getOffset());

        List<Venta> l = (List<Venta>) repository.list(params, "L");
        Long total = (Long) repository.list(params, "T");
        return VentaListResponse.builder()
                .page(pageable.getPageNumber() + 1)
                .total(total)
                .xpage(pageable.getPageSize())
                .list(l)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse save(VentaRequestDto ventaDto) {
        Venta venta = new Venta();
        venta.setIdventa(ventaDto.getIdVenta());
        venta.setSerie(ventaDto.getSerie());
        venta.setCorrelativo(ventaDto.getCorrelativo());
        Date fechaVenta = ventaDto.getFechaVenta();
        if (fechaVenta == null || ventaDto.getIdVenta() == null) {
            fechaVenta = new java.util.Date();
        }
        venta.setFechaventa(fechaVenta);
        venta.setIgv(ventaDto.getIgv());
        venta.setSubtotal(ventaDto.getSubtotal());
        venta.setCostoventa(ventaDto.getCostoVenta());
        venta.setCliente(ventaDto.getCliente());
        venta.setEmpleado(ventaDto.getEmpleado());
        venta.setTipoComprobante(ventaDto.getTipoComprobante());
        venta.setMetodoPago(normalizarMetodoPago(ventaDto.getMetodoPago()));
        String cond = (ventaDto.getCondicionPago() != null && !ventaDto.getCondicionPago().isBlank())
                ? ventaDto.getCondicionPago().trim().toUpperCase()
                : "CONTADO";
        venta.setCondicionPago(cond);
        venta.setFechaVencimientoPago(ventaDto.getFechaVencimientoPago());
        if ("CREDITO".equals(cond)) {
            venta.setSaldoPendiente(ventaDto.getSaldoPendiente() != null ? ventaDto.getSaldoPendiente() : ventaDto.getCostoVenta());
        } else {
            venta.setSaldoPendiente(0.0);
        }
        venta.setEstadoSunat(resolverEstadoSunatInicial(ventaDto.getEstadoSunat(), ventaDto.getTipoComprobante()));
        venta.setObservacionSunat(ventaDto.getObservacionSunat());
        return save(venta);
    }

    private String normalizarMetodoPago(String raw) {
        if (raw == null || raw.isBlank()) {
            return "EFECTIVO";
        }
        return raw.trim().toUpperCase();
    }

    private String resolverEstadoSunatInicial(String raw, newfarma.model.TipoComprobante tc) {
        if (raw != null && !raw.isBlank()) {
            return raw.trim().toUpperCase();
        }
        if (tc != null && tc.getIdtipocomprobante() != null &&
                (tc.getIdtipocomprobante() == 1L || tc.getIdtipocomprobante() == 2L)) {
            return "ACEPTADO";
        }
        return "NO_APLICA";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse save(Venta venta){
        BaseResponse response;
        Venta venta1;
        if(venta.getIdventa() != null) // actualiza un objeto existente
        {
            venta1 = ventaRepositoryJPA.findById(venta.getIdventa()).get();
            venta1.setCorrelativo(venta.getCorrelativo());
            venta1.setSerie(venta.getSerie());
            if (venta.getFechaventa() != null) {
                venta1.setFechaventa(venta.getFechaventa());
            }
            venta1.setIgv(venta.getIgv());
            venta1.setSubtotal(venta.getSubtotal());
            venta1.setCostoventa(venta.getCostoventa());
            venta1.setCliente(venta.getCliente());
            venta1.setEmpleado(venta.getEmpleado());
            venta1.setTipoComprobante(venta.getTipoComprobante());
            ventaRepositoryJPA.save(venta1);
            response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("UPDATE SUCESSFULLY").build();
        } else // crea un nuevo objeto
        {
            if (venta.getFechaventa() == null) {
                venta.setFechaventa(new java.util.Date());
            }
            if (venta.getEstadoVenta() == null) {
                venta.setEstadoVenta("COMPLETADA");
            }
            if (venta.getMontoExtornado() == null) {
                venta.setMontoExtornado(0.0);
            }
            if (venta.getMetodoPago() == null || venta.getMetodoPago().isBlank()) {
                venta.setMetodoPago("EFECTIVO");
            }
            if (venta.getCondicionPago() == null || venta.getCondicionPago().isBlank()) {
                venta.setCondicionPago("CONTADO");
            }
            if (venta.getSaldoPendiente() == null) {
                venta.setSaldoPendiente(0.0);
            }
            if (venta.getEstadoSunat() == null || venta.getEstadoSunat().isBlank()) {
                venta.setEstadoSunat("NO_APLICA");
            }
            boolean existName = ventaRepositoryJPA.existsVentaByCorrelativo(venta.getCorrelativo());
            if (!existName){
               Long idventa = ventaRepositoryJPA.save(venta).getIdventa();

                response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("SAVED SUCESSFULLY")
                        .idVenta(idventa)
                        .build();
            } else {
                response = BaseResponse.builder().status(500).code(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR)).message("NOT SUCESS BY CORRELATIVO EXISTE IN DB").build();
            }
        }

        return response;
    }

    /**
     * Procesa la devolución total o parcial de una venta:
     * actualiza unidades devueltas, restaura stock de productos, registra Kardex EXTORNO
     * y recalcula el neto facturado/comisionable en la venta.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse extornar(Long idVenta, ExtornoRequestDto request) {
        Venta venta = ventaRepositoryJPA.findById(idVenta)
                .orElseThrow(() -> new EntityNotFoundException("Venta no encontrada con ID: " + idVenta));

        if ("EXTORNADO".equalsIgnoreCase(venta.getEstadoVenta())) {
            return BaseResponse.builder()
                    .status(400)
                    .code(String.valueOf(HttpStatus.BAD_REQUEST))
                    .message("Esta venta ya se encuentra extornada en su totalidad.")
                    .build();
        }

        List<detalleventa> detalles = detalleVentaRepositoryJPA.listDetalleVentaById(idVenta.intValue());
        if (detalles == null || detalles.isEmpty()) {
            return BaseResponse.builder()
                    .status(400)
                    .code(String.valueOf(HttpStatus.BAD_REQUEST))
                    .message("La venta no tiene ítems registrados para extornar.")
                    .build();
        }

        Map<Long, detalleventa> detallePorId = detalles.stream()
                .collect(Collectors.toMap(detalleventa::getIddetalleventa, d -> d));

        String usuarioResp = resolveUsuarioResponsable(request.getUsuario());
        String comprobanteRef = (venta.getSerie() != null ? venta.getSerie() : "")
                + "-" + (venta.getCorrelativo() != null ? venta.getCorrelativo() : "");
        String motivoLimpio = request.getMotivo().trim();

        double montoDevolucionItems = 0.0;

        for (ExtornoRequestDto.ExtornoItemDto item : request.getItems()) {
            detalleventa det = detallePorId.get(item.getIdDetalleVenta());
            if (det == null) {
                return BaseResponse.builder()
                        .status(400)
                        .code(String.valueOf(HttpStatus.BAD_REQUEST))
                        .message("El ítem #" + item.getIdDetalleVenta() + " no pertenece a la venta #" + idVenta)
                        .build();
            }

            int vendidas = det.getUnidades() != null ? det.getUnidades() : 0;
            int yaDevueltas = det.getUnidadesDevueltas() != null ? det.getUnidadesDevueltas() : 0;
            int disponibles = vendidas - yaDevueltas;

            if (item.getCantidadDevolver() <= 0 || item.getCantidadDevolver() > disponibles) {
                String nombreProd = det.getProducto() != null ? det.getProducto().getNombre() : "Producto";
                return BaseResponse.builder()
                        .status(400)
                        .code(String.valueOf(HttpStatus.BAD_REQUEST))
                        .message("Cantidad inválida para '" + nombreProd + "'. Máximo disponible para devolución: " + disponibles)
                        .build();
            }

            double totalLinea = det.getTotal() != null ? det.getTotal()
                    : ((det.getCostounidad() != null ? det.getCostounidad() : 0.0) * vendidas);

            double montoItem;
            if (yaDevueltas == 0 && item.getCantidadDevolver() == vendidas) {
                montoItem = totalLinea;
            } else {
                double precioUnitarioEfectivo = vendidas > 0 ? (totalLinea / vendidas) : 0.0;
                montoItem = Math.round(precioUnitarioEfectivo * item.getCantidadDevolver() * 100.0) / 100.0;
            }
            montoDevolucionItems += montoItem;

            det.setUnidadesDevueltas(yaDevueltas + item.getCantidadDevolver());
            detalleVentaRepositoryJPA.save(det);

            Producto producto = det.getProducto();
            if (producto != null) {
                int stockAnterior = producto.getStock() != null ? producto.getStock() : 0;
                int stockNuevo = stockAnterior + item.getCantidadDevolver();
                producto.setStock(stockNuevo);
                productoRepositoryJPA.save(producto);

                Kardex kardex = Kardex.builder()
                        .producto(producto)
                        .fecha(LocalDateTime.now())
                        .tipoOperacion("EXTORNO")
                        .motivo("Extorno Venta #" + idVenta + " (" + comprobanteRef + "): " + motivoLimpio)
                        .cantidad(item.getCantidadDevolver())
                        .stockAnterior(stockAnterior)
                        .stockNuevo(stockNuevo)
                        .usuario(usuarioResp)
                        .build();
                kardexRepositoryJPA.save(kardex);
            }
        }

        boolean todosDevueltos = detalles.stream()
                .allMatch(d -> (d.getUnidadesDevueltas() != null ? d.getUnidadesDevueltas() : 0)
                        >= (d.getUnidades() != null ? d.getUnidades() : 0));

        double totalActual = venta.getCostoventa() != null ? venta.getCostoventa() : 0.0;
        double montoDevolucion = todosDevueltos
                ? totalActual
                : Math.min(totalActual, Math.round(montoDevolucionItems * 100.0) / 100.0);

        double nuevoTotal = todosDevueltos
                ? 0.0
                : Math.max(0.0, Math.round((totalActual - montoDevolucion) * 100.0) / 100.0);
        double nuevoSubtotal = Math.round((nuevoTotal / 1.18) * 100.0) / 100.0;
        double nuevoIgv = Math.round((nuevoTotal - nuevoSubtotal) * 100.0) / 100.0;

        venta.setCostoventa(nuevoTotal);
        venta.setSubtotal(nuevoSubtotal);
        venta.setIgv(nuevoIgv);
        venta.setMontoExtornado(Math.round(((venta.getMontoExtornado() != null ? venta.getMontoExtornado() : 0.0) + montoDevolucion) * 100.0) / 100.0);
        venta.setEstadoVenta(todosDevueltos ? "EXTORNADO" : "EXTORNADO_PARCIAL");
        venta.setMotivoExtorno(motivoLimpio);
        venta.setFechaExtorno(new Date());
        venta.setUsuarioExtorno(usuarioResp);
        ventaRepositoryJPA.save(venta);

        return BaseResponse.builder()
                .status(200)
                .code(String.valueOf(HttpStatus.OK))
                .idVenta(idVenta)
                .message(String.format("Extorno procesado (%s). Monto devuelto: S/ %.2f",
                        todosDevueltos ? "TOTAL" : "PARCIAL", montoDevolucion))
                .build();
    }

    private String resolveUsuarioResponsable(String usuarioParam) {
        if (usuarioParam != null && !usuarioParam.isBlank()) {
            return usuarioParam.trim();
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && !"anonymousUser".equals(auth.getName())) {
            return auth.getName();
        }
        return "Administrador";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResponse eliminar(Long id) {
        BaseResponse response;
        Venta venta = ventaRepositoryJPA.findById(id).orElseThrow(EntityNotFoundException::new);
        if (venta.getIdventa() != null)
        {
            ventaRepositoryJPA.delete(venta);
            response = BaseResponse.builder().status(200).code(String.valueOf(HttpStatus.OK)).message("DELETE SUCESSFULLY").build();
        } else {
            response = BaseResponse.builder().status(500).code(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR)).message("NOT SUCESS").build();
        }
        return response;
    }

    @Override
    public DashboardKpiResponse getDashboardKpis() {
        // 1. Resumen Ventas Hoy
        Double ventasHoyMonto = 0.0;
        Integer ventasHoyCantidad = 0;
        List<Object[]> hoyRows = ventaRepositoryJPA.getVentasHoySummary();
        if (hoyRows != null && !hoyRows.isEmpty() && hoyRows.get(0) != null) {
            Object[] r = hoyRows.get(0);
            ventasHoyMonto = r[0] != null ? ((Number) r[0]).doubleValue() : 0.0;
            ventasHoyCantidad = r[1] != null ? ((Number) r[1]).intValue() : 0;
        }
        Double ticketPromedio = ventasHoyCantidad > 0 ? (ventasHoyMonto / ventasHoyCantidad) : 0.0;

        // 2. Resumen Ventas Mes
        Double ventasMesMonto = 0.0;
        Integer ventasMesCantidad = 0;
        List<Object[]> mesRows = ventaRepositoryJPA.getVentasMesSummary();
        if (mesRows != null && !mesRows.isEmpty() && mesRows.get(0) != null) {
            Object[] r = mesRows.get(0);
            ventasMesMonto = r[0] != null ? ((Number) r[0]).doubleValue() : 0.0;
            ventasMesCantidad = r[1] != null ? ((Number) r[1]).intValue() : 0;
        }

        // 3. Resumen Stock Productos
        Integer stockCritico = 0;
        Integer stockAgotado = 0;
        Integer totalProductos = 0;
        if (productoRepositoryJPA != null) {
            List<Object[]> prodRows = productoRepositoryJPA.getStockAlertSummary();
            if (prodRows != null && !prodRows.isEmpty() && prodRows.get(0) != null) {
                Object[] r = prodRows.get(0);
                stockCritico = r[0] != null ? ((Number) r[0]).intValue() : 0;
                stockAgotado = r[1] != null ? ((Number) r[1]).intValue() : 0;
                totalProductos = r[2] != null ? ((Number) r[2]).intValue() : 0;
            }
        }

        // 4. Ventas por hora hoy
        List<DashboardKpiResponse.VentasHoraDto> porHora = new ArrayList<>();
        List<Object[]> horaRows = ventaRepositoryJPA.getVentasPorHoraHoy();
        if (horaRows != null) {
            for (Object[] hr : horaRows) {
                porHora.add(DashboardKpiResponse.VentasHoraDto.builder()
                        .hora(hr[0] != null ? ((Number) hr[0]).intValue() : 0)
                        .cantidad(hr[1] != null ? ((Number) hr[1]).intValue() : 0)
                        .total(hr[2] != null ? ((Number) hr[2]).doubleValue() : 0.0)
                        .build());
            }
        }

        // 5. Ventas por comprobante mes
        List<DashboardKpiResponse.VentasComprobanteDto> porComp = new ArrayList<>();
        List<Object[]> compRows = ventaRepositoryJPA.getVentasPorComprobanteMes();
        if (compRows != null) {
            for (Object[] cr : compRows) {
                porComp.add(DashboardKpiResponse.VentasComprobanteDto.builder()
                        .tipoComprobante(cr[0] != null ? cr[0].toString() : "TICKET")
                        .cantidad(cr[1] != null ? ((Number) cr[1]).intValue() : 0)
                        .total(cr[2] != null ? ((Number) cr[2]).doubleValue() : 0.0)
                        .build());
            }
        }

        // 6. Top Vendedores mes
        List<DashboardKpiResponse.VendedorRendimientoDto> topVendedores = new ArrayList<>();
        List<Object[]> vendRows = ventaRepositoryJPA.getTopVendedoresMes();
        if (vendRows != null) {
            for (Object[] vr : vendRows) {
                topVendedores.add(DashboardKpiResponse.VendedorRendimientoDto.builder()
                        .idEmpleado(vr[0] != null ? ((Number) vr[0]).longValue() : null)
                        .vendedor(vr[1] != null && !vr[1].toString().isBlank() ? vr[1].toString() : "No registrado")
                        .cantidadVentas(vr[2] != null ? ((Number) vr[2]).intValue() : 0)
                        .totalMonto(vr[3] != null ? ((Number) vr[3]).doubleValue() : 0.0)
                        .build());
            }
        }

        return DashboardKpiResponse.builder()
                .ventasHoyMonto(ventasHoyMonto)
                .ventasHoyCantidad(ventasHoyCantidad)
                .ticketPromedioHoy(ticketPromedio)
                .ventasMesMonto(ventasMesMonto)
                .ventasMesCantidad(ventasMesCantidad)
                .productosStockCritico(stockCritico)
                .productosAgotados(stockAgotado)
                .totalProductos(totalProductos)
                .ventasPorHoraHoy(porHora)
                .ventasPorComprobanteMes(porComp)
                .topVendedoresMes(topVendedores)
                .build();
    }

    @Override
    public List<EmpleadoRendimientoDto> getRendimientoEmpleados() {
        List<EmpleadoRendimientoDto> resultado = new ArrayList<>();
        List<Object[]> rows = ventaRepositoryJPA.getRendimientoEmpleadosAgregados();
        if (rows != null) {
            for (Object[] r : rows) {
                resultado.add(EmpleadoRendimientoDto.builder()
                        .idEmpleado(r[0] != null ? ((Number) r[0]).longValue() : null)
                        .empleado(r[1] != null && !r[1].toString().isBlank() ? r[1].toString() : "Sin Nombre")
                        .ventasHoy(r[2] != null ? ((Number) r[2]).doubleValue() : 0.0)
                        .ventasSemana(r[3] != null ? ((Number) r[3]).doubleValue() : 0.0)
                        .ventasMes(r[4] != null ? ((Number) r[4]).doubleValue() : 0.0)
                        .ventasAnio(r[5] != null ? ((Number) r[5]).doubleValue() : 0.0)
                        .totalTransacciones(r[6] != null ? ((Number) r[6]).intValue() : 0)
                        .build());
            }
        }
        return resultado;
    }
}
