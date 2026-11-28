package com.rescatto.explore;

import com.rescatto.business.BusinessType;
import com.rescatto.location.GeoMath;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acceso a datos de la búsqueda pública. Usa SQL con parámetros con nombre (nunca concatena valores):
 * los filtros son opcionales y la distancia (Haversine) se calcula en la base de datos.
 *
 * <p>Visible = publicación ACTIVE con unidades, fecha límite futura y negocio VERIFIED.
 * Con ubicación, primero se acota con una caja geográfica (usa el índice de latitud/longitud) y
 * solo entonces se aplica el radio exacto.
 */
@Repository
@RequiredArgsConstructor
public class ExploreQueryRepository {

    private static final String DISTANCE_SQL = """
            2 * %s * asin(least(1.0, sqrt(
                power(sin(radians(b.latitude::double precision - :lat) / 2), 2)
                + cos(radians(:lat)) * cos(radians(b.latitude::double precision))
                * power(sin(radians(b.longitude::double precision - :lng) / 2), 2)
            )))""".formatted(GeoMath.EARTH_RADIUS_KM);

    private final NamedParameterJdbcTemplate jdbc;

    public List<PublicListingResponse> search(SearchCriteria criteria, Instant now) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String inner = buildInnerQuery(criteria, now, params, null);
        String sql = "SELECT * FROM (" + inner + ") t " + radiusFilter(criteria)
                + " ORDER BY " + criteria.sort().orderBy() + " LIMIT :limit OFFSET :offset";
        params.addValue("limit", criteria.size());
        params.addValue("offset", (long) criteria.page() * criteria.size());
        return jdbc.query(sql, params, ROW_MAPPER);
    }

    public long count(SearchCriteria criteria, Instant now) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String inner = buildInnerQuery(criteria, now, params, null);
        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + inner + ") t " + radiusFilter(criteria),
                params, Long.class);
        return total == null ? 0 : total;
    }

    /** Una publicación visible por id (para el detalle). Distancia si se da ubicación. */
    public Optional<PublicListingResponse> findVisibleById(UUID id, Double latitude, Double longitude, Instant now) {
        SearchCriteria criteria = new SearchCriteria(latitude, longitude, 0, null, null, null, null, null, null,
                null, ExploreSort.DEADLINE, 0, 1);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String inner = buildInnerQuery(criteria, now, params, id);
        List<PublicListingResponse> rows = jdbc.query("SELECT * FROM (" + inner + ") t", params, ROW_MAPPER);
        return rows.stream().findFirst();
    }

    private String radiusFilter(SearchCriteria criteria) {
        return criteria.hasLocation() ? "WHERE t.distance_km <= :radius" : "";
    }

    private String buildInnerQuery(SearchCriteria criteria, Instant now, MapSqlParameterSource params, UUID onlyId) {
        StringBuilder where = new StringBuilder("""
                l.status = 'ACTIVE' AND l.available_quantity > 0 AND l.pickup_deadline > :now
                AND b.verification_status = 'VERIFIED'""");
        params.addValue("now", java.sql.Timestamp.from(now));

        String distanceColumn = "NULL::double precision";
        if (criteria.hasLocation()) {
            params.addValue("lat", criteria.latitude());
            params.addValue("lng", criteria.longitude());
            distanceColumn = DISTANCE_SQL;
            if (onlyId == null) {
                GeoMath.BoundingBox box = GeoMath.boundingBox(criteria.latitude(), criteria.longitude(),
                        criteria.radiusKm());
                where.append(" AND b.latitude BETWEEN :minLat AND :maxLat AND b.longitude BETWEEN :minLng AND :maxLng");
                params.addValue("minLat", box.minLatitude()).addValue("maxLat", box.maxLatitude())
                        .addValue("minLng", box.minLongitude()).addValue("maxLng", box.maxLongitude());
                params.addValue("radius", criteria.radiusKm());
            }
        }
        if (onlyId != null) {
            where.append(" AND l.id = :id");
            params.addValue("id", onlyId);
        }
        if (criteria.text() != null) {
            where.append(" AND (l.name ILIKE :text OR l.description ILIKE :text OR b.name ILIKE :text)");
            params.addValue("text", "%" + escapeLike(criteria.text()) + "%");
        }
        if (criteria.categoryId() != null) {
            where.append(" AND l.category_id = :categoryId");
            params.addValue("categoryId", criteria.categoryId());
        }
        if (criteria.free() != null) {
            where.append(" AND l.is_free = :free");
            params.addValue("free", criteria.free());
        }
        if (criteria.maxPrice() != null) {
            where.append(" AND l.rescue_price <= :maxPrice");
            params.addValue("maxPrice", criteria.maxPrice());
        }
        if (criteria.businessType() != null) {
            where.append(" AND b.business_type = :businessType");
            params.addValue("businessType", criteria.businessType().name());
        }
        // Horario de recogida: la ventana de la publicación debe solaparse con [from, to].
        if (criteria.pickupFrom() != null) {
            where.append(" AND l.pickup_deadline >= :pickupFrom");
            params.addValue("pickupFrom", java.sql.Timestamp.from(criteria.pickupFrom()));
        }
        if (criteria.pickupTo() != null) {
            where.append(" AND l.pickup_start <= :pickupTo");
            params.addValue("pickupTo", java.sql.Timestamp.from(criteria.pickupTo()));
        }

        return """
                SELECT l.id, l.name, l.description, l.image_url, l.original_price, l.rescue_price, l.is_free,
                       l.available_quantity, l.pickup_start, l.pickup_deadline, l.pickup_conditions, l.allergens,
                       l.created_at, c.id AS category_id, c.name AS category_name,
                       b.id AS business_id, b.name AS business_name, b.business_type, b.address, b.neighborhood,
                       b.city, b.latitude, b.longitude, b.image_url AS business_image_url,
                       %s AS distance_km
                FROM food_listing l
                JOIN business b ON b.id = l.business_id
                JOIN food_category c ON c.id = l.category_id
                WHERE %s""".formatted(distanceColumn, where);
    }

    /** Escapa los comodines de LIKE para que el texto del usuario se busque literalmente. */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static final RowMapper<PublicListingResponse> ROW_MAPPER = (ResultSet rs, int rowNumber) -> {
        BigDecimal original = rs.getBigDecimal("original_price");
        BigDecimal rescue = rs.getBigDecimal("rescue_price");
        Double distance = rs.getObject("distance_km") == null
                ? null : Math.round(rs.getDouble("distance_km") * 100.0) / 100.0;
        return new PublicListingResponse(
                rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("description"),
                rs.getString("image_url"), original, rescue, rs.getBoolean("is_free"),
                discountPercent(original, rescue), rs.getInt("available_quantity"),
                instant(rs, "pickup_start"), instant(rs, "pickup_deadline"), rs.getString("pickup_conditions"),
                rs.getString("allergens"),
                new PublicListingResponse.Category(rs.getShort("category_id"), rs.getString("category_name")),
                new PublicListingResponse.Business(rs.getObject("business_id", UUID.class),
                        rs.getString("business_name"), BusinessType.valueOf(rs.getString("business_type")),
                        rs.getString("address"), rs.getString("neighborhood"), rs.getString("city"),
                        rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"),
                        rs.getString("business_image_url")),
                distance);
    };

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getTimestamp(column).toInstant();
    }

    private static Integer discountPercent(BigDecimal original, BigDecimal rescue) {
        if (original == null || original.signum() <= 0 || rescue.compareTo(original) >= 0) {
            return null;
        }
        return BigDecimal.ONE.subtract(rescue.divide(original, 4, RoundingMode.HALF_UP))
                .multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
