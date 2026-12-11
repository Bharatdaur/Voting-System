package com.voting.system.repository;

import com.voting.system.entity.AuditLogEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {

    @Query("""
        SELECT a FROM AuditLogEntity a
        WHERE (:action IS NULL OR :action = '' OR UPPER(a.action) = UPPER(:action))
        ORDER BY a.createdAt DESC
        """)
    Page<AuditLogEntity> findFiltered(@Param("action") String action, Pageable pageable);
}
