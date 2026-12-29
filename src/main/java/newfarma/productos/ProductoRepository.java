package newfarma.productos;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import lombok.AllArgsConstructor;
import newfarma.productos.dto.ProductListRequest;
import newfarma.repository.BaseRepository;
import newfarma.utils.Util;
import newfarma.model.Producto;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
@AllArgsConstructor
public class ProductoRepository extends BaseRepository {
    private EntityManager entityManager;

    public Object list(ProductListRequest params, String mode) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery query = mode.equals("L") ? builder.createQuery(Producto.class) : builder.createQuery(Long.class);
        Root root = query.from(Producto.class);

        Map mapParam = Util.dtoTomap(params);
        Predicate criteriaParams = this.addCriterias(builder.conjunction(), builder, root, mapParam, List.of("nombre", "codbarra"), "eq");
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(criteriaParams);

        if (params.getSearch() != null && !params.getSearch().isBlank()) {
            Predicate search = builder.like(
                    builder.upper(builder.concat(root.get("nombre"), root.get("composicion"))),
                    "%" + params.getSearch().toUpperCase() + "%");
            predicates.add(search);
        }

        if (params.getIdLaboratorio() != null && params.getIdLaboratorio() > 0) {
            predicates.add(builder.equal(root.get("laboratorio").get("idlaboratorio"), params.getIdLaboratorio()));
        }

        if (params.getIdPresentacion() != null && params.getIdPresentacion() > 0) {
            predicates.add(builder.equal(root.get("presentacion").get("idpresentacion"), params.getIdPresentacion()));
        }

        if (params.getPrecioMin() != null && params.getPrecioMin() >= 0) {
            predicates.add(builder.greaterThanOrEqualTo(root.get("preciocaja"), params.getPrecioMin()));
        }

        if (params.getPrecioMax() != null && params.getPrecioMax() >= 0) {
            predicates.add(builder.lessThanOrEqualTo(root.get("preciocaja"), params.getPrecioMax()));
        }

        if (Boolean.TRUE.equals(params.getSoloConStock())) {
            predicates.add(builder.greaterThan(root.get("stock"), 0));
        }

        if (mode.equals("L") && params.getSortBy() != null && !params.getSortBy().isBlank()) {
            switch (params.getSortBy()) {
                case "precio_asc" -> query.orderBy(builder.asc(root.get("preciocaja")));
                case "precio_desc" -> query.orderBy(builder.desc(root.get("preciocaja")));
                case "stock_desc" -> query.orderBy(builder.desc(root.get("stock")));
                case "nombre_asc" -> query.orderBy(builder.asc(root.get("nombre")));
                default -> query.orderBy(builder.asc(root.get("idproducto")));
            }
        }

        return executePaginatedQuery(entityManager, query, root, builder, predicates, mode, params.getOffset(), params.getXpage());
    }
}
