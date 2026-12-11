package com.voting.system.audit;

import com.voting.system.entity.AuditLogEntity;
import com.voting.system.entity.Role;
import com.voting.system.repository.AuditLogRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists append-only security and administrative audit events.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Participates in the caller's transaction so events referencing newly created entities
     * (e.g., VOTER_REGISTERED) commit atomically with the parent record.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logEvent(
        UUID actorId,
        Role actorRole,
        String action,
        String targetType,
        String targetId,
        String ipAddress,
        String details
    ) {
        persist(actorId, actorRole, action, targetType, targetId, ipAddress, details);
    }

    /**
     * Runs in an independent REQUIRES_NEW transaction so security/failure events
     * persist even when the outer authentication request fails.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logSecurityEventIndependent(
        UUID actorId,
        Role actorRole,
        String action,
        String targetType,
        String targetId,
        String ipAddress,
        String details
    ) {
        persist(actorId, actorRole, action, targetType, targetId, ipAddress, details);
    }

    private void persist(
        UUID actorId,
        Role actorRole,
        String action,
        String targetType,
        String targetId,
        String ipAddress,
        String details
    ) {
        AuditLogEntity entry = new AuditLogEntity();
        entry.setActorId(actorId);
        entry.setActorRole(actorRole);
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setIpAddress(ipAddress);
        entry.setDetails(details);
        auditLogRepository.save(entry);
    }
}
