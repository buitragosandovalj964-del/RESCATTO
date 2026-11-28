package com.rescatto.listing;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FoodListingRepository extends JpaRepository<FoodListing, UUID> {

    /** ¿La publicación pertenece a este dueño? Distingue "no existe" de "es ajena" sin revelar nada: ambos = 404. */
    @Query("select count(l) > 0 from FoodListing l where l.id = :id and l.business.owner.id = :ownerId")
    boolean existsOwnedBy(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    @Query("select l from FoodListing l join fetch l.category join fetch l.business "
            + "where l.id = :id and l.business.owner.id = :ownerId")
    Optional<FoodListing> findOwned(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /** Bloquea solo la fila de la publicación (sin joins) para serializar ediciones y cambios de estado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from FoodListing l where l.id = :id")
    Optional<FoodListing> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = "select l from FoodListing l join fetch l.category join fetch l.business "
            + "where l.business.id = :businessId order by l.createdAt desc",
            countQuery = "select count(l) from FoodListing l where l.business.id = :businessId")
    Page<FoodListing> findByBusiness(@Param("businessId") UUID businessId, Pageable pageable);

    @Query(value = "select l from FoodListing l join fetch l.category join fetch l.business "
            + "where l.business.id = :businessId and l.status = :status order by l.createdAt desc",
            countQuery = "select count(l) from FoodListing l "
                    + "where l.business.id = :businessId and l.status = :status")
    Page<FoodListing> findByBusinessAndStatus(@Param("businessId") UUID businessId,
            @Param("status") ListingStatus status, Pageable pageable);

    /**
     * Descuento ATÓMICO de inventario (corazón de la consistencia): una sola sentencia que comprueba y
     * descuenta a la vez. PostgreSQL bloquea la fila mientras dura la transacción, así dos reservas
     * simultáneas se serializan y la segunda reevalúa la condición con el valor ya descontado.
     * Devuelve 0 filas si la publicación no está ACTIVE, venció, no alcanza el stock o su negocio no está verificado.
     * Al agotarse pasa a SOLD_OUT en la misma sentencia (en SQL, los SET leen los valores ANTERIORES de la fila).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE food_listing
               SET available_quantity = available_quantity - :quantity,
                   status = CASE WHEN available_quantity - :quantity = 0 THEN 'SOLD_OUT' ELSE status END,
                   updated_at = now()
             WHERE id = :id
               AND status = 'ACTIVE'
               AND available_quantity >= :quantity
               AND pickup_deadline > :now
               AND EXISTS (SELECT 1 FROM business b
                            WHERE b.id = food_listing.business_id AND b.verification_status = 'VERIFIED')
            """)
    int reserveUnits(@Param("id") UUID id, @Param("quantity") int quantity, @Param("now") Instant now);

    /** Devuelve unidades al inventario (cancelación). Una publicación agotada vuelve a ACTIVE. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE food_listing
               SET available_quantity = available_quantity + :quantity,
                   status = CASE WHEN status = 'SOLD_OUT' THEN 'ACTIVE' ELSE status END,
                   updated_at = now()
             WHERE id = :id
               AND status IN ('ACTIVE', 'SOLD_OUT')
               AND available_quantity + :quantity <= total_quantity
            """)
    int releaseUnits(@Param("id") UUID id, @Param("quantity") int quantity);

    /**
     * Publicaciones cuya ventana terminó y que ya no tienen reservas por recoger (esas se expiran primero).
     */
    @Query("select l.id from FoodListing l where l.status in :statuses and l.pickupDeadline <= :now "
            + "and not exists (select 1 from Reservation r where r.listing = l and r.status = :confirmed)")
    List<UUID> findDueForClosing(@Param("statuses") Collection<ListingStatus> statuses, @Param("now") Instant now,
            @Param("confirmed") com.rescatto.reservation.ReservationStatus confirmed, Pageable pageable);
}
