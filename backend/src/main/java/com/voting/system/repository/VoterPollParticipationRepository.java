package com.voting.system.repository;

import com.voting.system.entity.VoterPollParticipationEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoterPollParticipationRepository extends JpaRepository<VoterPollParticipationEntity, UUID> {

    boolean existsByPoll_IdAndVoter_Id(UUID pollId, UUID voterId);

    long countByPoll_Id(UUID pollId);

    long countByVoter_Id(UUID voterId);

    @Query("""
        SELECT vpp FROM VoterPollParticipationEntity vpp
        JOIN FETCH vpp.poll p
        WHERE vpp.voter.id = :voterId
        ORDER BY vpp.submittedAt DESC
        """)
    List<VoterPollParticipationEntity> findHistoryByVoterId(@Param("voterId") UUID voterId);

    @Query("""
        SELECT vpp FROM VoterPollParticipationEntity vpp
        JOIN FETCH vpp.voter v
        WHERE vpp.poll.id = :pollId
        ORDER BY vpp.submittedAt DESC
        """)
    List<VoterPollParticipationEntity> findParticipantsByPollId(@Param("pollId") UUID pollId);

    @Query("SELECT vpp.poll.id FROM VoterPollParticipationEntity vpp WHERE vpp.voter.id = :voterId")
    List<UUID> findVotedPollIdsByVoterId(@Param("voterId") UUID voterId);

    @Query("SELECT vpp.voter.id, COUNT(vpp) FROM VoterPollParticipationEntity vpp GROUP BY vpp.voter.id")
    List<Object[]> countParticipationPerVoter();
}
