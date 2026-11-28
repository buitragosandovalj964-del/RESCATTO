package com.rescatto.listing;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
}
