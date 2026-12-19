package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.config.CacheConfig;
import com.example.rafiq.project.dto.ProjectAssigneeDto;
import com.example.rafiq.project.dto.ProjectTaskResponse;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.entity.ProjectMemberId;
import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.enums.ProjectMemberStatus;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import com.example.rafiq.project.repository.ProjectMemberRepository;
import com.example.rafiq.project.repository.ProjectTaskRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;

@SpringJUnitConfig(
        classes = {
            CacheConfig.class,
            ProjectTaskCacheService.class,
            ProjectTaskCacheIntegrationTest.MockConfig.class
        })
class ProjectTaskCacheIntegrationTest {

    @TestConfiguration
    static class MockConfig {
        @Bean
        ProjectTaskRepository projectTaskRepository() {
            return mock(ProjectTaskRepository.class);
        }

        @Bean
        ProjectMemberRepository projectMemberRepository() {
            return mock(ProjectMemberRepository.class);
        }

        @Bean
        ApplicationUserRepository applicationUserRepository() {
            return mock(ApplicationUserRepository.class);
        }
    }

    @Autowired private ProjectTaskCacheService projectTaskCacheService;
    @Autowired private CacheManager cacheManager;
    @Autowired private ProjectTaskRepository projectTaskRepository;
    @Autowired private ProjectMemberRepository projectMemberRepository;
    @Autowired private ApplicationUserRepository applicationUserRepository;

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
        reset(projectTaskRepository, projectMemberRepository, applicationUserRepository);
    }

    @Test
    void getAllTasksForProject_cacheHitQueriesRepositoryOnce() {
        ProjectTask task = new ProjectTask();
        task.setId(UUID.randomUUID());
        task.setProjectId(PROJECT_ID);
        task.setTitle("Cached task");
        task.setStatus(ProjectTaskStatus.TODO);
        task.setCreatedAt(Instant.now());
        task.setUpdatedAt(Instant.now());

        when(projectTaskRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of(task));

        List<ProjectTaskResponse> first = projectTaskCacheService.getAllTasksForProject(PROJECT_ID);
        List<ProjectTaskResponse> second = projectTaskCacheService.getAllTasksForProject(PROJECT_ID);

        assertThat(first).isEqualTo(second);
        verify(projectTaskRepository, times(1)).findByProjectId(PROJECT_ID);
    }

    @Test
    void evictProjectTasks_clearsCacheAndForcesReload() {
        ProjectTask task = new ProjectTask();
        task.setId(UUID.randomUUID());
        task.setProjectId(PROJECT_ID);
        task.setTitle("Task");
        task.setStatus(ProjectTaskStatus.TODO);
        task.setCreatedAt(Instant.now());
        task.setUpdatedAt(Instant.now());

        when(projectTaskRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of(task));

        projectTaskCacheService.getAllTasksForProject(PROJECT_ID);
        projectTaskCacheService.evictProjectTasks(PROJECT_ID);
        projectTaskCacheService.getAllTasksForProject(PROJECT_ID);

        verify(projectTaskRepository, times(2)).findByProjectId(PROJECT_ID);
    }

    @Test
    void getAcceptedAssignees_cacheHitQueriesRepositoryOnce() {
        ProjectMember member = new ProjectMember();
        member.setId(new ProjectMemberId(PROJECT_ID, USER_ID));
        member.setRole(ProjectMemberRole.MEMBER);
        member.setStatus(ProjectMemberStatus.ACCEPTED);

        ApplicationUserEntity user = mock(ApplicationUserEntity.class);
        when(user.getId()).thenReturn(USER_ID);
        when(user.getUsername()).thenReturn("youssef");

        when(projectMemberRepository.findByIdProjectIdAndStatus(
                        PROJECT_ID, ProjectMemberStatus.ACCEPTED))
                .thenReturn(List.of(member));
        when(applicationUserRepository.findAllById(Set.of(USER_ID))).thenReturn(List.of(user));

        List<ProjectAssigneeDto> first = projectTaskCacheService.getAcceptedAssignees(PROJECT_ID);
        List<ProjectAssigneeDto> second = projectTaskCacheService.getAcceptedAssignees(PROJECT_ID);

        assertThat(first).isEqualTo(second);
        verify(projectMemberRepository, times(1))
                .findByIdProjectIdAndStatus(PROJECT_ID, ProjectMemberStatus.ACCEPTED);
    }
}
