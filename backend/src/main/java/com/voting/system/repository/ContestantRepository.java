package com.voting.system.repository;

import com.voting.system.entity.ContestantEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContestantRepository extends JpaRepository<ContestantEntity, UUID> {

    @Query("""
        SELECT c FROM ContestantEntity c
        WHERE (:search IS NULL OR :search = ''
               OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.department) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY c.fullName ASC
        """)
    List<ContestantEntity> searchContestants(@Param("search") String search);
}
