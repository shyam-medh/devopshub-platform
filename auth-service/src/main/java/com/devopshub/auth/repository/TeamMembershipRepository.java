package com.devopshub.auth.repository;

import com.devopshub.auth.entity.TeamMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TeamMembershipRepository extends JpaRepository<TeamMembership, Long> {

    @Query("select m from TeamMembership m join fetch m.user where m.team.id = :teamId order by m.user.username")
    List<TeamMembership> findByTeamIdWithUser(Long teamId);

    @Query("select m from TeamMembership m join fetch m.team where m.user.id = :userId")
    List<TeamMembership> findByUserIdWithTeam(Long userId);

    Optional<TeamMembership> findByTeamIdAndUserId(Long teamId, Long userId);

    long countByTeamId(Long teamId);
}
