package newfarma.marketing;

import newfarma.model.ProductoRecomendacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRecomendacionRepositoryJPA extends JpaRepository<ProductoRecomendacion, Long> {

    @Query(value = "SELECT recomendado_id, SUM(score) as total_score " +
            "FROM producto_recomendacion " +
            "WHERE producto_id IN (:productIds) AND recomendado_id NOT IN (:productIds) " +
            "GROUP BY recomendado_id " +
            "ORDER BY total_score DESC " +
            "LIMIT :limit", nativeQuery = true)
    List<Object[]> findTopRecommendedIds(@Param("productIds") List<Long> productIds, @Param("limit") int limit);

    @Query(value = "SELECT COUNT(DISTINCT producto_id) FROM producto_recomendacion", nativeQuery = true)
    Long countDistinctProductosConRecomendacion();

    @Modifying
    @Query(value = "TRUNCATE TABLE producto_recomendacion", nativeQuery = true)
    void truncateAll();

    /**
     * Calcula en SQL nativo los top 5 productos co-ocurridos por cada producto vendido en detalleventa
     * usando las últimas 25,000 ventas para mantener rapidez e impacto nulo en memoria Java.
     */
    @Modifying
    @Query(value = "INSERT INTO producto_recomendacion (producto_id, recomendado_id, score, updated_at) " +
            "SELECT producto_id, recomendado_id, co_count, NOW(6) FROM ( " +
            "  SELECT dv1.producto_idproducto AS producto_id, " +
            "         dv2.producto_idproducto AS recomendado_id, " +
            "         COUNT(*) AS co_count, " +
            "         ROW_NUMBER() OVER (PARTITION BY dv1.producto_idproducto ORDER BY COUNT(*) DESC, dv2.producto_idproducto ASC) AS rn " +
            "  FROM ( " +
            "    SELECT DISTINCT d.venta_idventa, d.producto_idproducto " +
            "    FROM detalleventa d " +
            "    JOIN (SELECT idventa FROM venta ORDER BY idventa DESC LIMIT 25000) rv ON rv.idventa = d.venta_idventa " +
            "    WHERE d.producto_idproducto IS NOT NULL " +
            "  ) dv1 " +
            "  JOIN ( " +
            "    SELECT DISTINCT d.venta_idventa, d.producto_idproducto " +
            "    FROM detalleventa d " +
            "    JOIN (SELECT idventa FROM venta ORDER BY idventa DESC LIMIT 25000) rv2 ON rv2.idventa = d.venta_idventa " +
            "    WHERE d.producto_idproducto IS NOT NULL " +
            "  ) dv2 ON dv1.venta_idventa = dv2.venta_idventa AND dv1.producto_idproducto <> dv2.producto_idproducto " +
            "  GROUP BY dv1.producto_idproducto, dv2.producto_idproducto " +
            ") ranked " +
            "WHERE ranked.rn <= 5", nativeQuery = true)
    int rebuildCoOccurrenceMatrix();
}
