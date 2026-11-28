package com.rescatto.impact;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Consultas de agregación para el panel del negocio y la página pública de impacto.
 * Todos los indicadores se calculan desde los datos reales (nada se guarda duplicado ni se inventa).
 *
 * <p><b>Cohorte:</b> publicaciones realmente publicadas (ACTIVE, SOLD_OUT, COMPLETED, EXPIRED; no borradores
 * ni canceladas) cuya recogida empieza en el rango [from, to). Todas las unidades se atribuyen a la
 * publicación, así los números siempre cuadran entre sí.
 */
@Repository
@RequiredArgsConstructor
public class ImpactQueryRepository {

    /** Zona horaria de las agrupaciones por día (el piloto es Colombia). */
    public static final String TIME_ZONE = "America/Bogota";

    private static final String COHORT = """
            l.status IN ('ACTIVE', 'SOLD_OUT', 'COMPLETED', 'EXPIRED')
            AND l.pickup_start >= :from AND l.pickup_start < :to""";

    private final NamedParameterJdbcTemplate jdbc;

    // ---------------------------------------------------------------- Totales

    public record Totals(
            long unitsPublished,
            long unitsPublishedFinished,
            long unitsUnsold,
            long unitsPickedUp,
            long unitsPickedUpInFinished,
            long unitsPending,
            long unitsNoShow,
            long unitsNoShowInFinished,
            long cancelledReservations,
            BigDecimal revenue,
            BigDecimal recoveredValue,
            BigDecimal estimatedKg) {
    }

    /** Totales de un negocio, o de toda la plataforma si {@code businessId} es nulo. */
    public Totals totals(UUID businessId, Instant from, Instant to) {
        MapSqlParameterSource params = params(businessId, from, to);
        String businessFilter = businessId == null ? "" : "AND l.business_id = :businessId";

        long[] listingNumbers = jdbc.queryForObject("""
                SELECT COALESCE(SUM(l.total_quantity), 0),
                       COALESCE(SUM(l.total_quantity) FILTER (WHERE l.status IN ('COMPLETED', 'EXPIRED')), 0),
                       COALESCE(SUM(l.available_quantity) FILTER (WHERE l.status IN ('COMPLETED', 'EXPIRED')), 0)
                  FROM food_listing l
                 WHERE %s %s""".formatted(COHORT, businessFilter), params,
                (rs, row) -> new long[] {rs.getLong(1), rs.getLong(2), rs.getLong(3)});

        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(r.quantity) FILTER (WHERE r.status = 'PICKED_UP'), 0)                       AS picked,
                       COALESCE(SUM(r.quantity) FILTER (WHERE r.status = 'PICKED_UP'
                                                          AND l.status IN ('COMPLETED', 'EXPIRED')), 0)         AS picked_finished,
                       COALESCE(SUM(r.quantity) FILTER (WHERE r.status = 'CONFIRMED'), 0)                       AS pending,
                       COALESCE(SUM(r.quantity) FILTER (WHERE r.status = 'EXPIRED'), 0)                         AS no_show,
                       COALESCE(SUM(r.quantity) FILTER (WHERE r.status = 'EXPIRED'
                                                          AND l.status IN ('COMPLETED', 'EXPIRED')), 0)         AS no_show_finished,
                       COUNT(*) FILTER (WHERE r.status = 'CANCELLED')                                           AS cancelled,
                       COALESCE(SUM(r.total_price) FILTER (WHERE r.status = 'PICKED_UP'), 0)                    AS revenue,
                       COALESCE(SUM(r.quantity * COALESCE(l.original_price, r.unit_price))
                                FILTER (WHERE r.status = 'PICKED_UP'), 0)                                       AS recovered_value,
                       COALESCE(SUM(r.quantity * c.kg_per_unit) FILTER (WHERE r.status = 'PICKED_UP'), 0)       AS kg
                  FROM reservation r
                  JOIN food_listing l ON l.id = r.listing_id
                  JOIN food_category c ON c.id = l.category_id
                 WHERE %s %s""".formatted(COHORT, businessFilter), params,
                (rs, row) -> new Totals(listingNumbers[0], listingNumbers[1], listingNumbers[2],
                        rs.getLong("picked"), rs.getLong("picked_finished"), rs.getLong("pending"),
                        rs.getLong("no_show"), rs.getLong("no_show_finished"), rs.getLong("cancelled"),
                        rs.getBigDecimal("revenue"), rs.getBigDecimal("recovered_value"), rs.getBigDecimal("kg")));
    }

    // ---------------------------------------------------------------- Series y desgloses

    public record DailyPoint(LocalDate day, long unitsPublished, long unitsPickedUp, BigDecimal revenue) {
    }

    /** Un punto por día con actividad (el servicio rellena con ceros los días sin datos). */
    public List<DailyPoint> daily(UUID businessId, Instant from, Instant to) {
        MapSqlParameterSource params = params(businessId, from, to);
        String businessFilter = businessId == null ? "" : "AND l.business_id = :businessId";
        return jdbc.query("""
                SELECT (l.pickup_start AT TIME ZONE '%1$s')::date AS day,
                       SUM(l.total_quantity) AS published,
                       COALESCE(SUM(p.picked), 0) AS picked,
                       COALESCE(SUM(p.revenue), 0) AS revenue
                  FROM food_listing l
                  LEFT JOIN (SELECT listing_id, SUM(quantity) AS picked, SUM(total_price) AS revenue
                               FROM reservation WHERE status = 'PICKED_UP' GROUP BY listing_id) p ON p.listing_id = l.id
                 WHERE %2$s %3$s
                 GROUP BY 1 ORDER BY 1""".formatted(TIME_ZONE, COHORT, businessFilter), params,
                (rs, row) -> new DailyPoint(rs.getObject("day", LocalDate.class), rs.getLong("published"),
                        rs.getLong("picked"), rs.getBigDecimal("revenue")));
    }

    public record RankedItem(String name, long unitsPickedUp, BigDecimal revenue) {
    }

    public List<RankedItem> topProducts(UUID businessId, Instant from, Instant to, int limit) {
        MapSqlParameterSource params = params(businessId, from, to).addValue("limit", limit);
        return jdbc.query("""
                SELECT l.name, SUM(r.quantity) AS picked, SUM(r.total_price) AS revenue
                  FROM reservation r JOIN food_listing l ON l.id = r.listing_id
                 WHERE r.status = 'PICKED_UP' AND %s AND l.business_id = :businessId
                 GROUP BY l.name ORDER BY picked DESC, l.name LIMIT :limit""".formatted(COHORT), params,
                (rs, row) -> new RankedItem(rs.getString("name"), rs.getLong("picked"), rs.getBigDecimal("revenue")));
    }

    public record CategoryShare(String category, long unitsPickedUp, BigDecimal estimatedKg) {
    }

    public List<CategoryShare> byCategory(UUID businessId, Instant from, Instant to) {
        MapSqlParameterSource params = params(businessId, from, to);
        String businessFilter = businessId == null ? "" : "AND l.business_id = :businessId";
        RowMapper<CategoryShare> mapper = (rs, row) -> new CategoryShare(rs.getString("category"),
                rs.getLong("picked"), rs.getBigDecimal("kg"));
        return jdbc.query("""
                SELECT c.name AS category, SUM(r.quantity) AS picked, SUM(r.quantity * c.kg_per_unit) AS kg
                  FROM reservation r JOIN food_listing l ON l.id = r.listing_id
                  JOIN food_category c ON c.id = l.category_id
                 WHERE r.status = 'PICKED_UP' AND %s %s
                 GROUP BY c.name ORDER BY picked DESC, c.name""".formatted(COHORT, businessFilter), params, mapper);
    }

    // ---------------------------------------------------------------- Estado actual de las publicaciones

    public record ListingStateCounts(long active, long soldOut, long draft) {
    }

    public ListingStateCounts listingStates(UUID businessId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FILTER (WHERE status = 'ACTIVE'),
                       COUNT(*) FILTER (WHERE status = 'SOLD_OUT'),
                       COUNT(*) FILTER (WHERE status = 'DRAFT')
                  FROM food_listing WHERE business_id = :businessId""",
                new MapSqlParameterSource("businessId", businessId),
                (rs, row) -> new ListingStateCounts(rs.getLong(1), rs.getLong(2), rs.getLong(3)));
    }

    private static MapSqlParameterSource params(UUID businessId, Instant from, Instant to) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("from", Timestamp.from(from)).addValue("to", Timestamp.from(to));
        if (businessId != null) {
            params.addValue("businessId", businessId);
        }
        return params;
    }
}
