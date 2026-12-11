package com.voting.system.repository;

import com.voting.system.entity.PollContestantEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PollContestantRepository extends JpaRepository<PollContestantEntity, UUID> {

    boolean existsByPoll_IdAndContestant_Id(UUID pollId, UUID contestantId);

    Optional<PollContestantEntity> findByPoll_IdAndContestant_Id(UUID pollId, UUID contestantId);

    @Query("""
        SELECT pc FROM PollContestantEntity pc
        JOIN FETCH pc.contestant c
        WHERE pc.poll.id = :pollId
        ORDER BY c.fullName ASC
        """)
    List<PollContestantEntity> findByPollIdWithContestant(@Param("pollId") UUID pollId);

    long countByPoll_Id(UUID pollId);

    boolean existsByContestant_Id(UUID contestantId);
}
