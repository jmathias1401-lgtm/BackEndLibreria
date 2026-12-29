package newfarma.marketing;

import newfarma.marketing.dto.CalculoEnvioResponseDto;
import newfarma.marketing.dto.MarketingKpiResponseDto;
import newfarma.marketing.dto.SugerenciasResponseDto;
import newfarma.model.Laboratorio;
import newfarma.model.Producto;
import newfarma.model.ZonaEnvio;
import newfarma.productos.ProductoRepositoryJPA;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Pruebas Unitarias - MarketingService")
class MarketingServiceTest {

    @Mock private BusquedaLogRepositoryJPA busquedaLogRepository;
    @Mock private ProductoRecomendacionRepositoryJPA recomendacionRepository;
    @Mock private ZonaEnvioRepositoryJPA zonaEnvioRepository;
    @Mock private EnvioConsultaLogRepositoryJPA envioConsultaLogRepository;
    @Mock private ProductoRepositoryJPA productoRepositoryJPA;

    @InjectMocks private MarketingService service;

    private Producto prodA;
    private Producto prodB;
    private ZonaEnvio zonaHuanuco;

    @BeforeEach
    void setUp() {
        Laboratorio lab = new Laboratorio(1L, "ARTESCO");
        prodA = new Producto();
        prodA.setIdproducto(1L);
        prodA.setNombre("CUADERNO A4");
        prodA.setPreciocaja(12.5);
        prodA.setStock(20);
        prodA.setLaboratorio(lab);

        prodB = new Producto();
        prodB.setIdproducto(2L);
        prodB.setNombre("LAPICERO AZUL");
        prodB.setPreciocaja(3.5);
        prodB.setStock(15);
        prodB.setLaboratorio(lab);

        zonaHuanuco = ZonaEnvio.builder()
                .idzona(3L)
                .codigoPostal("10001")
                .ciudad("Huánuco Ciudad")
                .departamento("Huánuco")
                .tarifa(8.0)
                .diasMin(1)
                .diasMax(1)
                .envioGratisDesde(150.0)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Sugerencias predictivas retorna marcas y productos coincidentes")
    void obtenerSugerencias_ShouldReturnBrandsAndProducts() {
        when(productoRepositoryJPA.findMatchingBrandNames("cua")).thenReturn(List.of("ARTESCO"));
        when(productoRepositoryJPA.findTopPredictiveMatches("cua")).thenReturn(List.of(prodA));

        SugerenciasResponseDto res = service.obtenerSugerencias("cua");

        assertThat(res.getMarcas()).containsExactly("ARTESCO");
        assertThat(res.getProductos()).hasSize(1);
        assertThat(res.getProductos().get(0).getNombre()).isEqualTo("CUADERNO A4");
    }

    @Test
    @DisplayName("Recomendaciones cruzadas retorna co-ocurrencias precalculadas")
    void obtenerRecomendaciones_ShouldUsePrecomputedMatrix() {
        Object[] row = new Object[]{2L, 14};
        when(recomendacionRepository.findTopRecommendedIds(List.of(1L), 8)).thenReturn(Collections.singletonList(row));
        when(productoRepositoryJPA.findAvailableByIds(List.of(2L))).thenReturn(List.of(prodB));
        when(productoRepositoryJPA.findPopularFallback(anyList(), anyInt())).thenReturn(Collections.emptyList());

        List<Producto> recs = service.obtenerRecomendaciones(List.of(1L), 4);

        assertThat(recs).hasSize(1);
        assertThat(recs.get(0).getIdproducto()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Calcula envío gratis cuando subtotal supera el umbral")
    void calcularEnvio_WhenSubtotalReachesThreshold_ShouldBeFree() {
        when(zonaEnvioRepository.findByActivoTrueOrderByTarifaAscCiudadAsc()).thenReturn(List.of(zonaHuanuco));
        when(zonaEnvioRepository.searchByQuery("10001")).thenReturn(List.of(zonaHuanuco));

        CalculoEnvioResponseDto free = service.calcularEnvio("10001", 160.0);
        assertThat(free.isEnvioGratis()).isTrue();
        assertThat(free.getCostoEnvio()).isEqualTo(0.0);

        CalculoEnvioResponseDto paid = service.calcularEnvio("10001", 50.0);
        assertThat(paid.isEnvioGratis()).isFalse();
        assertThat(paid.getCostoEnvio()).isEqualTo(8.0);
        assertThat(paid.getMontoFaltanteEnvioGratis()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("KPIs de marketing consolida tasa de zero-results")
    void obtenerKpisMarketing_ShouldComputeZeroResultRate() {
        Object[] totalsRow = new Object[]{100L, 15L};
        when(busquedaLogRepository.getSearchTotals()).thenReturn(Collections.singletonList(totalsRow));
        when(busquedaLogRepository.findTopZeroResultsTerms()).thenReturn(Collections.emptyList());
        when(busquedaLogRepository.findTopSearchedTerms()).thenReturn(Collections.emptyList());
        when(envioConsultaLogRepository.findTopShippingQueries()).thenReturn(Collections.emptyList());
        when(recomendacionRepository.countDistinctProductosConRecomendacion()).thenReturn(350L);

        MarketingKpiResponseDto kpis = service.obtenerKpisMarketing();
        assertThat(kpis.getTotalBusquedas()).isEqualTo(100L);
        assertThat(kpis.getTotalZeroResults()).isEqualTo(15L);
        assertThat(kpis.getTasaZeroResults()).isEqualTo(15.0);
        assertThat(kpis.getProductosConRecomendacion()).isEqualTo(350L);
    }
}
