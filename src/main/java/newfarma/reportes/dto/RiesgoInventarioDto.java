package newfarma.reportes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RiesgoInventarioDto {
    private Integer diasStockoutCritico;
    private Integer diasStockoutAmbar;
    private Integer diasStockMuertoFiltro;

    private Double valorInventarioCosto;
    private Double coberturaPromedioDias;

    private Integer totalRojo;
    private Integer totalAmbar;
    private Integer totalVerde;

    private List<StockoutItem> top20Stockout;

    private Integer totalProductosMuertos;
    private Double capitalAtrapadoTotal;
    private List<DeadStockItem> stockMuerto;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class StockoutItem {
        private Long idproducto;
        private String nombre;
        private String marca;
        private Integer stockActual;
        private Integer unidadesVendidas30d;
        private Double ventaDiariaProm;
        private Double diasStockRestante;
        private Double ultimoCosto;
        private String semaforo;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DeadStockItem {
        private Long idproducto;
        private String nombre;
        private String marca;
        private Integer stock;
        private Double costoUnitario;
        private Double capitalAtrapado;
        private String ultimaVenta;
        private Integer diasSinVenta;
        private String semaforo;
    }
}
