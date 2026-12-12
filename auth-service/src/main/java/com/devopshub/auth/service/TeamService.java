package com.devopshub.auth.service;

import com.devopshub.auth.dto.MemberRequest;
import com.devopshub.auth.dto.MemberResponse;
import com.devopshub.auth.dto.TeamDetailResponse;
import com.devopshub.auth.dto.TeamRequest;
import com.devopshub.auth.dto.TeamResponse;
import com.devopshub.auth.entity.Team;
import com.devopshub.auth.entity.TeamMembership;
import com.devopshub.auth.entity.TeamRole;
import com.devopshub.auth.entity.User;
import com.devopshub.auth.repository.TeamMembershipRepository;
import com.devopshub.auth.repository.TeamRepository;
import com.devopshub.auth.repository.UserRepository;
import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.common.security.AuthenticatedUser;
import com.devopshub.common.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class TeamService {

    private final TeamRepository teams;
    private final TeamMembershipRepository memberships;
    private final UserRepository users;

    public TeamService(TeamRepository teams, TeamMembershipRepository memberships, UserRepository users) {
        this.teams = teams;
        this.memberships = memberships;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Page<TeamResponse> list(Pageable pageable) {
        return teams.findAll(pageable).map(t -> TeamResponse.from(t, memberships.countByTeamId(t.getId())));
    }

    @Transactional(readOnly = true)
    public TeamDetailResponse get(Long id) {
        Team team = find(id);
        List<MemberResponse> members = memberships.findByTeamIdWithUser(id).stream().map(MemberResponse::from).toList();
        return new TeamDetailResponse(TeamResponse.from(team, members.size()), members);
    }

    public TeamResponse create(TeamRequest request) {
        String name = request.name().trim();
        if (teams.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("TEAM_NAME_TAKEN", "Team '" + name + "' already exists");
        }
        return TeamResponse.from(teams.save(new Team(name, request.description())), 0);
    }

    public TeamResponse update(Long id, TeamRequest request) {
        Team team = find(id);
        String name = request.name().trim();
        if (!team.getName().equalsIgnoreCase(name) && teams.existsByNameIgnoreCase(name)) {
            throw DevOpsHubException.conflict("TEAM_NAME_TAKEN", "Team '" + name + "' already exists");
        }
        team.setName(name);
        team.setDescription(request.description());
        return TeamResponse.from(teams.save(team), memberships.countByTeamId(id));
    }

    public void delete(Long id) {
        teams.delete(find(id));
    }

    public MemberResponse addMember(Long teamId, MemberRequest request) {
        Team team = find(teamId);
        assertCanManage(teamId);
        User user = users.findById(request.userId())
                .orElseThrow(() -> DevOpsHubException.notFound("User not found with id " + request.userId()));
        if (memberships.findByTeamIdAndUserId(teamId, user.getId()).isPresent()) {
            throw DevOpsHubException.conflict("ALREADY_MEMBER", "User is already a member of this team");
        }
        TeamRole role = request.role() != null ? request.role() : TeamRole.MEMBER;
        return MemberResponse.from(memberships.save(new TeamMembership(team, user, role)));
    }

    public MemberResponse changeMemberRole(Long teamId, Long userId, TeamRole role) {
        find(teamId);
        assertCanManage(teamId);
        TeamMembership membership = findMembership(teamId, userId);
        if (membership.getRole() == TeamRole.MAINTAINER && role == TeamRole.MEMBER) {
            assertNotLastMaintainer(teamId);
        }
        membership.setRole(role);
        return MemberResponse.from(memberships.save(membership));
    }

    public void removeMember(Long teamId, Long userId) {
        find(teamId);
        assertCanManage(teamId);
        TeamMembership membership = findMembership(teamId, userId);
        if (membership.getRole() == TeamRole.MAINTAINER) {
            assertNotLastMaintainer(teamId);
        }
        memberships.delete(membership);
    }

    /** ADMIN, or a MAINTAINER of this team (checked against the database, not the possibly stale token). */
    private void assertCanManage(Long teamId) {
        AuthenticatedUser caller = CurrentUser.require();
        if (caller.isAdmin()) {
            return;
        }
        boolean maintainer = memberships.findByTeamIdAndUserId(teamId, caller.id())
                .map(m -> m.getRole() == TeamRole.MAINTAINER).orElse(false);
        if (!maintainer) {
            throw DevOpsHubException.forbidden("Only an ADMIN or a maintainer of this team can manage its members");
        }
    }

    private void assertNotLastMaintainer(Long teamId) {
        long maintainers = memberships.findByTeamIdWithUser(teamId).stream()
                .filter(m -> m.getRole() == TeamRole.MAINTAINER).count();
        if (maintainers <= 1) {
            throw DevOpsHubException.unprocessable("LAST_MAINTAINER", "A team must keep at least one maintainer");
        }
    }

    private TeamMembership findMembership(Long teamId, Long userId) {
        return memberships.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> DevOpsHubException.notFound("User " + userId + " is not a member of team " + teamId));
    }

    private Team find(Long id) {
        return teams.findById(id).orElseThrow(() -> DevOpsHubException.notFound("Team not found with id " + id));
    }
}
