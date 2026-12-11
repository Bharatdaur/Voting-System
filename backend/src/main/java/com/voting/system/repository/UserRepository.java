package com.voting.system.repository;

import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEnrollmentNumberIgnoreCase(String enrollmentNumber);

    long countByRole(Role role);

    long countByRoleAndActive(Role role, boolean active);

    @Query("""
        SELECT u FROM UserEntity u
        WHERE u.role = 'VOTER'
          AND (:active IS NULL OR u.active = :active)
          AND (:search IS NULL OR :search = ''
               OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(u.enrollmentNumber) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY u.createdAt DESC
        """)
    List<UserEntity> searchVoters(@Param("search") String search, @Param("active") Boolean active);
}
