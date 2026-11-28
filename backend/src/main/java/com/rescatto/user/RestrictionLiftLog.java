package com.rescatto.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/** Auditoría: quién y cuándo levantó manualmente una restricción (R8). */
@Getter
@Setter
@Entity
@Table(name = "restriction_lift_log")
public class RestrictionLiftLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "lifted_by", nullable = false)
    private UUID liftedBy;

    @Column(name = "lifted_at", nullable = false)
    private Instant liftedAt;

    @Column(name = "restricted_until_before", nullable = false)
    private Instant restrictedUntilBefore;
}
