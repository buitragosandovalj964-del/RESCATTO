package com.rescatto.business;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BusinessRepository extends JpaRepository<Business, UUID> {

    boolean existsByOwnerId(UUID ownerId);

    Optional<Business> findByOwnerId(UUID ownerId);

    /** Bloquea la fila para que dueño y admin no se pisen al cambiar datos y estado a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Business b where b.owner.id = :ownerId")
    Optional<Business> findByOwnerIdForUpdate(@Param("ownerId") UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Business b where b.id = :id")
    Optional<Business> findByIdForUpdate(@Param("id") UUID id);

    @Query("select b from Business b join fetch b.owner where b.id = :id")
    Optional<Business> findWithOwnerById(@Param("id") UUID id);

    // Los más antiguos primero: el admin atiende la cola en orden de llegada.
    @Query(value = "select b from Business b join fetch b.owner order by b.createdAt asc",
            countQuery = "select count(b) from Business b")
    Page<Business> findAllWithOwner(Pageable pageable);

    @Query(value = "select b from Business b join fetch b.owner "
            + "where b.verificationStatus = :status order by b.createdAt asc",
            countQuery = "select count(b) from Business b where b.verificationStatus = :status")
    Page<Business> findByStatusWithOwner(@Param("status") VerificationStatus status, Pageable pageable);
}
