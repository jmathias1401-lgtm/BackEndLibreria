package newfarma.reportes;

import newfarma.model.ConfiguracionMeta;
import newfarma.model.Venta;
import newfarma.reportes.dto.ReportesActionsDto;
import newfarma.utils.BaseResponse;
import newfarma.venta.VentaRepositoryJPA;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportesGerencialesServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private ConfiguracionMetaRepositoryJPA configRepo;

    @Mock
    private VentaRepositoryJPA ventaRepo;

    private ReportesGerencialesService service;

    @BeforeEach
    void setUp() {
        service = new ReportesGerencialesService(jdbcTemplate, configRepo, ventaRepo);
    }

    @Test
    void evaluarSemaforoMargen_clasificaCorrectamente() {
        assertEquals("ROJO", service.evaluarSemaforoMargen(5.0, 10.0));
        assertEquals("AMBAR", service.evaluarSemaforoMargen(15.0, 10.0));
        assertEquals("VERDE", service.evaluarSemaforoMargen(25.0, 10.0));
    }

    @Test
    void actualizarConfiguracion_guardaValoresValidos() {
        ConfiguracionMeta existing = ConfiguracionMeta.builder()
                .id(1L).metaDiaria(1500.0).margenMinimoAlerta(10.0)
                .diasStockoutCritico(7).diasStockoutAmbar(10).diasStockMuerto(90).build();
        when(configRepo.findById(1L)).thenReturn(Optional.of(existing));
        when(configRepo.save(any(ConfiguracionMeta.class))).thenAnswer(i -> i.getArgument(0));

        ConfiguracionMeta updated = service.actualizarConfiguracion(
                new ReportesActionsDto.ActualizarMetaRequestDto(2500.0, 12.0, 5, 12, 60));

        assertEquals(2500.0, updated.getMetaDiaria());
        assertEquals(12.0, updated.getMargenMinimoAlerta());
        assertEquals(5, updated.getDiasStockoutCritico());
        assertEquals(12, updated.getDiasStockoutAmbar());
        assertEquals(60, updated.getDiasStockMuerto());
    }

    @Test
    void registrarAbonoCredito_liquidaSaldoCuandoPagaTotal() {
        Venta v = new Venta();
        v.setIdventa(10L);
        v.setCondicionPago("CREDITO");
        v.setSaldoPendiente(100.0);
        when(ventaRepo.findById(10L)).thenReturn(Optional.of(v));

        BaseResponse resp = service.registrarAbonoCredito(10L, 100.0);

        assertEquals(200, resp.getStatus());
        assertEquals(0.0, v.getSaldoPendiente());
        assertEquals("CONTADO", v.getCondicionPago());
        verify(ventaRepo).save(v);
    }

    @Test
    void registrarAbonoCredito_rechazaMontoInvalido() {
        BaseResponse resp = service.registrarAbonoCredito(10L, 0.0);
        assertEquals(400, resp.getStatus());
        verify(ventaRepo, never()).save(any());
    }
}
