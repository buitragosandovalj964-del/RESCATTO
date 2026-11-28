package com.rescatto.notification;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query(value = "select n from Notification n where n.userId = :userId order by n.createdAt desc",
            countQuery = "select count(n) from Notification n where n.userId = :userId")
    Page<Notification> findByUser(@Param("userId") UUID userId, Pageable pageable);

    @Query(value = "select n from Notification n where n.userId = :userId and n.readAt is null order by n.createdAt desc",
            countQuery = "select count(n) from Notification n where n.userId = :userId and n.readAt is null")
    Page<Notification> findUnreadByUser(@Param("userId") UUID userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(UUID userId);

    /** Solo encuentra la notificación si es del usuario: una ajena es indistinguible de una inexistente (404). */
    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.userId = :userId and n.readAt is null")
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);
}
