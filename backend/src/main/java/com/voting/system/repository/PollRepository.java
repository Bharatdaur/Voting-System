package com.voting.system.repository;

import com.voting.system.entity.PollEntity;
import com.voting.system.entity.PollStatus;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PollRepository extends JpaRepository<PollEntity, UUID> {

    List<PollEntity> findAllByOrderByCreatedAtDesc();

    List<PollEntity> findByStatusOrderByStartTimeAsc(PollStatus status);

    List<PollEntity> findByStatusInOrderByStartTimeAsc(Collection<PollStatus> statuses);

    long countByStatus(PollStatus status);

    @Query("SELECT p FROM PollEntity p ORDER BY p.createdAt DESC")
    List<PollEntity> findRecentPolls();
}
