package com.rescatto.user;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestrictionLiftLogRepository extends JpaRepository<RestrictionLiftLog, UUID> {

    List<RestrictionLiftLog> findByUserIdOrderByLiftedAtDesc(UUID userId);
}
