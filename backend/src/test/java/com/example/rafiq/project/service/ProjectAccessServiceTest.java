package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProjectAccessServiceTest {

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;

    private ProjectAccessService service;

    @BeforeEach
    void setUp() {
        service = new ProjectAccessService(projectRepository, projectMemberRepository);
    }

    @Test
    void requireMember_succeedsForAcceptedMemberAndOwner() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        ProjectMember acceptedMember = member(ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED);
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(acceptedMember));

        assertThat(service.requireMember(PROJECT_ID, USER_ID)).isSameAs(acceptedMember);

        ProjectMember acceptedOwner = member(ProjectMemberRole.OWNER, ProjectMemberStatus.ACCEPTED);
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(acceptedOwner));

        assertThat(service.requireMember(PROJECT_ID, USER_ID)).isSameAs(acceptedOwner);
    }

    @Test
    void requireMember_throwsNotFoundWhenProjectMissing() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.requireMember(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void requireMember_throwsForbiddenForPendingOrNonMember() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(member(ProjectMemberRole.MEMBER, ProjectMemberStatus.PENDING)));

        assertThatThrownBy(() -> service.requireMember(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireMember(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void requireOwner_succeedsForAcceptedOwner() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        ProjectMember acceptedOwner = member(ProjectMemberRole.OWNER, ProjectMemberStatus.ACCEPTED);
        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(acceptedOwner));

        assertThat(service.requireOwner(PROJECT_ID, USER_ID)).isSameAs(acceptedOwner);
    }

    @Test
    void requireOwner_throwsForbiddenForAcceptedMemberPendingOwnerAndNonMember() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(member(ProjectMemberRole.MEMBER, ProjectMemberStatus.ACCEPTED)));
        assertThatThrownBy(() -> service.requireOwner(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(member(ProjectMemberRole.OWNER, ProjectMemberStatus.PENDING)));
        assertThatThrownBy(() -> service.requireOwner(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        when(projectMemberRepository.findByIdProjectIdAndIdUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.requireOwner(PROJECT_ID, USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private ProjectMember member(ProjectMemberRole role, ProjectMemberStatus status) {
        ProjectMember member = new ProjectMember();
        member.setId(new ProjectMemberId(PROJECT_ID, USER_ID));
        member.setRole(role);
        member.setStatus(status);
        return member;
    }
}
