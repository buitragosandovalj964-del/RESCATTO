package com.rescatto.impact;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Agregados para la página pública de impacto. Solo cuentan reservas REALMENTE recogidas (PICKED_UP)
 * y solo devuelven totales: nunca datos de personas.
 */
@Repository
@RequiredArgsConstructor
public class PublicImpactQueryRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public record Totals(long completedReservations, long unitsRecovered, BigDecimal estimatedKg,
            long listingsWithRescue, long participatingBusinesses, long participatingOrganizations) {
    }

    /** {@code since} nulo = desde el inicio de la plataforma. */
    public Totals totals(Instant since) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)                                               AS reservations,
                       COALESCE(SUM(r.quantity), 0)                           AS units,
                       COALESCE(SUM(r.quantity * c.kg_per_unit), 0)           AS kg,
                       COUNT(DISTINCT r.listing_id)                           AS listings,
                       COUNT(DISTINCT l.business_id)                          AS businesses,
                       COUNT(DISTINCT u.id) FILTER (WHERE u.client_type = 'ORGANIZATION') AS organizations
                  FROM reservation r
                  JOIN food_listing l ON l.id = r.listing_id
                  JOIN food_category c ON c.id = l.category_id
                  JOIN app_user u ON u.id = r.client_id
                 WHERE r.status = 'PICKED_UP' %s""".formatted(sinceFilter(since)), params(since),
                (rs, row) -> new Totals(rs.getLong("reservations"), rs.getLong("units"), rs.getBigDecimal("kg"),
                        rs.getLong("listings"), rs.getLong("businesses"), rs.getLong("organizations")));
    }

    public long verifiedBusinesses() {
        Long total = jdbc.getJdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM business WHERE verification_status = 'VERIFIED'", Long.class);
        return total == null ? 0 : total;
    }

    public record ZoneImpact(String city, String neighborhood, long unitsRecovered, BigDecimal estimatedKg,
            long businesses) {
    }

    public List<ZoneImpact> byZone(Instant since) {
        return jdbc.query("""
                SELECT b.city, b.neighborhood, SUM(r.quantity) AS units, SUM(r.quantity * c.kg_per_unit) AS kg,
                       COUNT(DISTINCT b.id) AS businesses
                  FROM reservation r
                  JOIN food_listing l ON l.id = r.listing_id
                  JOIN business b ON b.id = l.business_id
                  JOIN food_category c ON c.id = l.category_id
                 WHERE r.status = 'PICKED_UP' %s
                 GROUP BY b.city, b.neighborhood
                 ORDER BY units DESC, b.city, b.neighborhood LIMIT 12""".formatted(sinceFilter(since)), params(since),
                (rs, row) -> new ZoneImpact(rs.getString("city"), rs.getString("neighborhood"), rs.getLong("units"),
                        rs.getBigDecimal("kg"), rs.getLong("businesses")));
    }

    public record CategoryImpact(String category, long unitsRecovered, BigDecimal estimatedKg) {
    }

    public List<CategoryImpact> byCategory(Instant since) {
        return jdbc.query("""
                SELECT c.name AS category, SUM(r.quantity) AS units, SUM(r.quantity * c.kg_per_unit) AS kg
                  FROM reservation r
                  JOIN food_listing l ON l.id = r.listing_id
                  JOIN food_category c ON c.id = l.category_id
                 WHERE r.status = 'PICKED_UP' %s
                 GROUP BY c.name ORDER BY units DESC, c.name""".formatted(sinceFilter(since)), params(since),
                (rs, row) -> new CategoryImpact(rs.getString("category"), rs.getLong("units"), rs.getBigDecimal("kg")));
    }

    public record KgFactor(String category, BigDecimal kgPerUnit) {
    }

    /** Los factores son datos (tabla food_category): la metodología publicada es exactamente la que se usa. */
    public List<KgFactor> kgFactors() {
        return jdbc.getJdbcTemplate().query("SELECT name, kg_per_unit FROM food_category ORDER BY id",
                (rs, row) -> new KgFactor(rs.getString("name"), rs.getBigDecimal("kg_per_unit")));
    }

    private static String sinceFilter(Instant since) {
        return since == null ? "" : "AND r.picked_up_at >= :since";
    }

    private static MapSqlParameterSource params(Instant since) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (since != null) {
            params.addValue("since", Timestamp.from(since));
        }
        return params;
    }
}
