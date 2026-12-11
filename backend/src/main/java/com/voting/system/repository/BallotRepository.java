package com.voting.system.repository;

import com.voting.system.entity.BallotEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BallotRepository extends JpaRepository<BallotEntity, UUID> {

    long countByPollId(UUID pollId);

    boolean existsByPollIdAndContestantId(UUID pollId, UUID contestantId);

    boolean existsByContestantId(UUID contestantId);

    /**
     * Derives poll results directly from anonymous BALLOTS via COUNT() and GROUP BY.
     * LEFT JOIN ensures contestants with 0 votes appear in rankings.
     */
    @Query(value = """
        SELECT
            c.id AS contestant_id,
            c.full_name AS full_name,
            c.department AS department,
            c.study_year AS study_year,
            c.photo_url AS photo_url,
            COUNT(b.id) AS total_votes
        FROM poll_contestants pc
        JOIN contestants c ON c.id = pc.contestant_id
        LEFT JOIN ballots b
            ON b.poll_id = pc.poll_id
           AND b.contestant_id = pc.contestant_id
        WHERE pc.poll_id = :pollId
        GROUP BY c.id, c.full_name, c.department, c.study_year, c.photo_url
        ORDER BY total_votes DESC, c.full_name ASC
        """, nativeQuery = true)
    List<ContestantVoteTallyProjection> aggregateResultsByPollId(@Param("pollId") UUID pollId);

    interface ContestantVoteTallyProjection {
        UUID getContestantId();
        String getFullName();
        String getDepartment();
        Integer getStudyYear();
        String getPhotoUrl();
        Long getTotalVotes();
    }
}
