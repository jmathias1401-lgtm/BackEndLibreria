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
import newfarma.venta.dto.ExtornoRequestDto;
import newfarma.venta.dto.VentaListRequest;
import newfarma.venta.dto.VentaListResponse;
import newfarma.utils.BaseResponse;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Pruebas Unitarias - VentaService")
class VentaServiceTest {
    @Mock private ventaRepository repository;
    @Mock private VentaRepositoryJPA ventaRepositoryJPA;
    @Mock private ProductoRepositoryJPA productoRepositoryJPA;
    @Mock private DetalleVentaRepositoryJPA detalleVentaRepositoryJPA;
    @Mock private KardexRepositoryJPA kardexRepositoryJPA;
    @InjectMocks private VentaService service;
    private Venta sample;

    @BeforeEach void setUp() {
        sample = new Venta(); sample.setIdventa(1L);
        sample.setSerie("B001"); sample.setCorrelativo("00001");
    }

    @Nested @DisplayName("list()") class ListTests {
        @Test @DisplayName("Retorna lista y total")
        void list_ShouldReturnResponse() {
            VentaListRequest p = new VentaListRequest(); p.setPage(1); p.setXpage(10);
            when(repository.list(any(), eq("L"))).thenReturn(List.of(sample));
            when(repository.list(any(), eq("T"))).thenReturn(1L);
            VentaListResponse r = service.list(p);
            assertThat(r.getList()).hasSize(1);
        }
    }
    @Nested @DisplayName("save()") class SaveTests {
        @Test @DisplayName("Actualiza venta existente")
        void save_WhenIdNotNull_ShouldUpdate() {
            when(ventaRepositoryJPA.findById(1L)).thenReturn(Optional.of(sample));
            when(ventaRepositoryJPA.save(any())).thenReturn(sample);
            assertThat(service.save(sample).getStatus()).isEqualTo(200);
        }
        @Test @DisplayName("Crea nueva venta cuando correlativo no existe")
        void save_WhenNew_ShouldCreate() {
            Venta nuevo = new Venta(); nuevo.setSerie("B002"); nuevo.setCorrelativo("00002");
            when(ventaRepositoryJPA.existsVentaByCorrelativo("00002")).thenReturn(false);
            when(ventaRepositoryJPA.save(any())).thenReturn(nuevo);
            assertThat(service.save(nuevo).getStatus()).isEqualTo(200);
        }
        @Test @DisplayName("Error 500 si correlativo ya existe")
        void save_WhenDuplicate_ShouldReturnError() {
            Venta dup = new Venta(); dup.setSerie("B001"); dup.setCorrelativo("00001");
            when(ventaRepositoryJPA.existsVentaByCorrelativo("00001")).thenReturn(true);
            assertThat(service.save(dup).getStatus()).isEqualTo(500);
        }
        @Test @DisplayName("Guarda venta mediante DTO")
        void save_WithDto_ShouldSucceed() {
            newfarma.venta.dto.VentaRequestDto dto = new newfarma.venta.dto.VentaRequestDto();
            dto.setSerie("B003");
            dto.setCorrelativo("00003");
            when(ventaRepositoryJPA.existsVentaByCorrelativo("00003")).thenReturn(false);
            when(ventaRepositoryJPA.save(any())).thenAnswer(invocation -> {
                Venta v = invocation.getArgument(0);
                assertThat(v.getFechaventa()).isNotNull();
                return sample;
            });
            assertThat(service.save(dto).getStatus()).isEqualTo(200);
        }
    }
    @Nested @DisplayName("eliminar()") class EliminarTests {
        @Test @DisplayName("Elimina venta existente")
        void eliminar_WhenExists_ShouldDelete() {
            when(ventaRepositoryJPA.findById(1L)).thenReturn(Optional.of(sample));
            assertThat(service.eliminar(1L).getStatus()).isEqualTo(200);
        }
        @Test @DisplayName("Retorna 500 si id de venta es nulo")
        void eliminar_WhenIdNull_ShouldReturn500() {
            Venta noId = new Venta();
            when(ventaRepositoryJPA.findById(2L)).thenReturn(Optional.of(noId));
            assertThat(service.eliminar(2L).getStatus()).isEqualTo(500);
        }
        @Test @DisplayName("Lanza excepcion si no existe")
        void eliminar_WhenNotFound_ShouldThrow() {
            when(ventaRepositoryJPA.findById(99L)).thenReturn(Optional.empty());
            assertThrows(EntityNotFoundException.class, () -> service.eliminar(99L));
        }
    }
    @Nested @DisplayName("getDashboardKpis()") class DashboardKpiTests {
        @Test @DisplayName("Calcula metricas de ventas y stock correctamente")
        void getDashboardKpis_ShouldReturnAggregates() {
            Object[] hoyRow = new Object[]{150.0, 5};
            when(ventaRepositoryJPA.getVentasHoySummary()).thenReturn(Collections.singletonList(hoyRow));

            Object[] mesRow = new Object[]{2400.0, 40};
            when(ventaRepositoryJPA.getVentasMesSummary()).thenReturn(Collections.singletonList(mesRow));

            Object[] prodRow = new Object[]{12, 3, 100};
            when(productoRepositoryJPA.getStockAlertSummary()).thenReturn(Collections.singletonList(prodRow));

            Object[] hrRow = new Object[]{10, 2, 80.0};
            when(ventaRepositoryJPA.getVentasPorHoraHoy()).thenReturn(Collections.singletonList(hrRow));

            Object[] compRow = new Object[]{"BOLETA", 30, 1800.0};
            when(ventaRepositoryJPA.getVentasPorComprobanteMes()).thenReturn(Collections.singletonList(compRow));

            Object[] vendRow = new Object[]{1L, "Juan Perez", 25, 1500.0};
            when(ventaRepositoryJPA.getTopVendedoresMes()).thenReturn(Collections.singletonList(vendRow));

            DashboardKpiResponse res = service.getDashboardKpis();
            assertThat(res.getVentasHoyMonto()).isEqualTo(150.0);
            assertThat(res.getVentasHoyCantidad()).isEqualTo(5);
            assertThat(res.getTicketPromedioHoy()).isEqualTo(30.0);
            assertThat(res.getVentasMesMonto()).isEqualTo(2400.0);
            assertThat(res.getProductosStockCritico()).isEqualTo(12);
            assertThat(res.getProductosAgotados()).isEqualTo(3);
            assertThat(res.getTotalProductos()).isEqualTo(100);
            assertThat(res.getVentasPorHoraHoy()).hasSize(1);
            assertThat(res.getVentasPorComprobanteMes()).hasSize(1);
            assertThat(res.getTopVendedoresMes()).hasSize(1);
        }

        @Test @DisplayName("Calcula rendimiento de empleados acumulado")
        void getRendimientoEmpleados_ShouldReturnAggregatedMetrics() {
            Object[] row = new Object[]{1L, "Jorge Jorge", 150.0, 750.0, 3000.0, 15000.0, 45};
            when(ventaRepositoryJPA.getRendimientoEmpleadosAgregados()).thenReturn(Collections.singletonList(row));

            java.util.List<newfarma.venta.dto.EmpleadoRendimientoDto> lista = service.getRendimientoEmpleados();
            assertThat(lista).hasSize(1);
            newfarma.venta.dto.EmpleadoRendimientoDto dto = lista.get(0);
            assertThat(dto.getIdEmpleado()).isEqualTo(1L);
            assertThat(dto.getEmpleado()).isEqualTo("Jorge Jorge");
            assertThat(dto.getVentasHoy()).isEqualTo(150.0);
            assertThat(dto.getVentasSemana()).isEqualTo(750.0);
            assertThat(dto.getVentasMes()).isEqualTo(3000.0);
            assertThat(dto.getVentasAnio()).isEqualTo(15000.0);
            assertThat(dto.getTotalTransacciones()).isEqualTo(45);
        }
    }

    @Nested @DisplayName("extornar()") class ExtornoTests {
        @Test @DisplayName("Procesa extorno parcial, restaura stock, registra Kardex y recalcula totales")
        void extornar_PartialReturn_ShouldRestoreStockAndUpdateTotals() {
            sample.setCostoventa(100.0);
            sample.setSubtotal(84.75);
            sample.setIgv(15.25);
            sample.setEstadoVenta("COMPLETADA");
            sample.setMontoExtornado(0.0);

            Producto prod = new Producto();
            prod.setIdproducto(10L);
            prod.setNombre("Cuaderno A4");
            prod.setStock(5);

            detalleventa det = new detalleventa();
            det.setIddetalleventa(50L);
            det.setVenta(sample);
            det.setProducto(prod);
            det.setUnidades(4);
            det.setUnidadesDevueltas(0);
            det.setCostounidad(25.0);
            det.setTotal(100.0);

            ExtornoRequestDto req = ExtornoRequestDto.builder()
                    .motivo("Cambio de producto")
                    .usuario("JOSE")
                    .items(List.of(new ExtornoRequestDto.ExtornoItemDto(50L, 1)))
                    .build();

            when(ventaRepositoryJPA.findById(1L)).thenReturn(Optional.of(sample));
            when(detalleVentaRepositoryJPA.listDetalleVentaById(1)).thenReturn(List.of(det));

            BaseResponse res = service.extornar(1L, req);

            assertThat(res.getStatus()).isEqualTo(200);
            assertThat(prod.getStock()).isEqualTo(6);
            assertThat(det.getUnidadesDevueltas()).isEqualTo(1);
            assertThat(sample.getCostoventa()).isEqualTo(75.0);
            assertThat(sample.getMontoExtornado()).isEqualTo(25.0);
            assertThat(sample.getEstadoVenta()).isEqualTo("EXTORNADO_PARCIAL");
            verify(kardexRepositoryJPA, times(1)).save(any(Kardex.class));
        }

        @Test @DisplayName("Procesa extorno total dejando total neto en 0 y estado EXTORNADO")
        void extornar_FullReturn_ShouldZeroTotalsAndMarkExtornado() {
            sample.setCostoventa(50.0);
            sample.setEstadoVenta("COMPLETADA");
            sample.setMontoExtornado(0.0);

            Producto prod = new Producto();
            prod.setIdproducto(10L);
            prod.setNombre("Lapicero");
            prod.setStock(10);

            detalleventa det = new detalleventa();
            det.setIddetalleventa(60L);
            det.setVenta(sample);
            det.setProducto(prod);
            det.setUnidades(2);
            det.setUnidadesDevueltas(0);
            det.setCostounidad(25.0);
            det.setTotal(50.0);

            ExtornoRequestDto req = ExtornoRequestDto.builder()
                    .motivo("Disconformidad del cliente")
                    .usuario("JOSE")
                    .items(List.of(new ExtornoRequestDto.ExtornoItemDto(60L, 2)))
                    .build();

            when(ventaRepositoryJPA.findById(1L)).thenReturn(Optional.of(sample));
            when(detalleVentaRepositoryJPA.listDetalleVentaById(1)).thenReturn(List.of(det));

            BaseResponse res = service.extornar(1L, req);

            assertThat(res.getStatus()).isEqualTo(200);
            assertThat(prod.getStock()).isEqualTo(12);
            assertThat(sample.getCostoventa()).isEqualTo(0.0);
            assertThat(sample.getMontoExtornado()).isEqualTo(50.0);
            assertThat(sample.getEstadoVenta()).isEqualTo("EXTORNADO");
        }

        @Test @DisplayName("Rechaza si la cantidad a devolver supera lo disponible")
        void extornar_ExceedingQuantity_ShouldReturn400() {
            sample.setCostoventa(50.0);
            sample.setEstadoVenta("COMPLETADA");

            Producto prod = new Producto();
            prod.setNombre("Lapicero");

            detalleventa det = new detalleventa();
            det.setIddetalleventa(60L);
            det.setProducto(prod);
            det.setUnidades(2);
            det.setUnidadesDevueltas(1);

            ExtornoRequestDto req = ExtornoRequestDto.builder()
                    .motivo("Devolución")
                    .items(List.of(new ExtornoRequestDto.ExtornoItemDto(60L, 2)))
                    .build();

            when(ventaRepositoryJPA.findById(1L)).thenReturn(Optional.of(sample));
            when(detalleVentaRepositoryJPA.listDetalleVentaById(1)).thenReturn(List.of(det));

            BaseResponse res = service.extornar(1L, req);

            assertThat(res.getStatus()).isEqualTo(400);
            verify(productoRepositoryJPA, never()).save(any());
            verify(kardexRepositoryJPA, never()).save(any());
        }
    }
}