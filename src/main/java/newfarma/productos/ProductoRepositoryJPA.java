package newfarma.productos;

import newfarma.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRepositoryJPA extends JpaRepository<Producto, Long> {
    @Query(value = "from Producto p where p.codigoproducto = ?1 ")
    public List<Producto> findByCodigoproducto(String codigo);

    public boolean existsProductoByCodbarra(String codigo);

    public boolean existsProductoByCodigoproducto(String codigo);

    @Query(value = "select * from producto p where p.idproducto =?1", nativeQuery = true)
    public List<Producto> listProductosById(Integer productId);

    @Query(value = "select count(*) from Producto", nativeQuery = true)
    public Integer CountProduct();

    @Query(value = "SELECT COUNT(CASE WHEN stock <= 5 THEN 1 END), COUNT(CASE WHEN stock = 0 THEN 1 END), COUNT(*) FROM producto", nativeQuery = true)
    public List<Object[]> getStockAlertSummary();

    @Query(value = "SELECT p.* FROM producto p " +
            "LEFT JOIN laboratorio l ON p.laboratorio_idlaboratorio = l.idlaboratorio " +
            "WHERE (UPPER(p.nombre) LIKE CONCAT('%', UPPER(:q), '%') " +
            "   OR UPPER(COALESCE(p.composicion, '')) LIKE CONCAT('%', UPPER(:q), '%') " +
            "   OR UPPER(COALESCE(l.nombrelaboratorio, '')) LIKE CONCAT('%', UPPER(:q), '%')) " +
            "ORDER BY CASE WHEN p.stock > 0 THEN 0 ELSE 1 END, " +
            "         CASE WHEN UPPER(p.nombre) LIKE CONCAT(UPPER(:q), '%') THEN 0 ELSE 1 END, " +
            "         p.nombre ASC " +
            "LIMIT 8", nativeQuery = true)
    List<Producto> findTopPredictiveMatches(@Param("q") String q);

    @Query(value = "SELECT p.* FROM producto p WHERE p.idproducto IN (:ids) AND p.stock > 0", nativeQuery = true)
    List<Producto> findAvailableByIds(@Param("ids") List<Long> ids);

    @Query(value = "SELECT p.* FROM producto p WHERE p.idproducto IN (:ids)", nativeQuery = true)
    List<Producto> findAllByIdList(@Param("ids") List<Long> ids);

    @Query(value = "SELECT p.* FROM producto p WHERE p.stock > 0 AND p.idproducto NOT IN (:excludeIds) ORDER BY p.stock DESC, p.idproducto ASC LIMIT :limit", nativeQuery = true)
    List<Producto> findPopularFallback(@Param("excludeIds") List<Long> excludeIds, @Param("limit") int limit);

    @Query(value = "SELECT p.* FROM producto p WHERE p.stock > 0 ORDER BY p.stock DESC, p.idproducto ASC LIMIT :limit", nativeQuery = true)
    List<Producto> findTopAvailableFallback(@Param("limit") int limit);

    @Query(value = "SELECT l.nombrelaboratorio FROM laboratorio l WHERE UPPER(l.nombrelaboratorio) LIKE CONCAT('%', UPPER(:q), '%') ORDER BY l.nombrelaboratorio ASC LIMIT 5", nativeQuery = true)
    List<String> findMatchingBrandNames(@Param("q") String q);
}
