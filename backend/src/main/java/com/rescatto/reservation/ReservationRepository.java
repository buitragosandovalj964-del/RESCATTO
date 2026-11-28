package com.rescatto.reservation;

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
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    boolean existsByPickupCode(String pickupCode);

    long countByClientIdAndStatusIn(UUID clientId, Collection<ReservationStatus> statuses);

    boolean existsByListingIdAndStatus(UUID listingId, ReservationStatus status);

    List<Reservation> findByListingIdAndStatus(UUID listingId, ReservationStatus status);

    @Query("select coalesce(sum(r.quantity), 0) from Reservation r where r.listing.id = :listingId and r.status = :status")
    long sumQuantityByListingAndStatus(@Param("listingId") UUID listingId, @Param("status") ReservationStatus status);

    /** Bloquea la fila de la reserva. Orden global de bloqueos: usuario -> publicación -> reserva. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") UUID id);

    // ---- Propiedad: solo devuelven algo si la reserva es del actor (ajena o inexistente => vacío => 404) ----

    @Query("select r.listing.id from Reservation r where r.id = :id and r.client.id = :clientId")
    Optional<UUID> findListingIdOfClientReservation(@Param("id") UUID id, @Param("clientId") UUID clientId);

    @Query("select r.listing.id from Reservation r where r.id = :id and r.listing.business.owner.id = :ownerId")
    Optional<UUID> findListingIdOfBusinessReservation(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    @Query("select r from Reservation r join fetch r.listing l join fetch l.business b "
            + "where r.id = :id and r.client.id = :clientId")
    Optional<Reservation> findOfClient(@Param("id") UUID id, @Param("clientId") UUID clientId);

    @Query("select r from Reservation r join fetch r.listing l join fetch r.client "
            + "where r.id = :id and l.business.owner.id = :ownerId")
    Optional<Reservation> findOfBusiness(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    // ---- Listados ----

    @Query(value = "select r from Reservation r join fetch r.listing l join fetch l.business "
            + "where r.client.id = :clientId and r.status in :statuses order by r.createdAt desc",
            countQuery = "select count(r) from Reservation r where r.client.id = :clientId and r.status in :statuses")
    Page<Reservation> findOfClientByStatuses(@Param("clientId") UUID clientId,
            @Param("statuses") Collection<ReservationStatus> statuses, Pageable pageable);

    @Query(value = "select r from Reservation r join fetch r.listing l join fetch r.client "
            + "where l.business.owner.id = :ownerId and r.status in :statuses order by r.createdAt desc",
            countQuery = "select count(r) from Reservation r where r.listing.business.owner.id = :ownerId "
                    + "and r.status in :statuses")
    Page<Reservation> findOfBusinessByStatuses(@Param("ownerId") UUID ownerId,
            @Param("statuses") Collection<ReservationStatus> statuses, Pageable pageable);

    // ---- Expiración ----

    @Query("select r.id from Reservation r where r.status = :confirmed and r.listing.pickupDeadline <= :now "
            + "order by r.listing.pickupDeadline")
    List<UUID> findDueToExpire(@Param("confirmed") ReservationStatus confirmed, @Param("now") Instant now,
            Pageable pageable);
}
