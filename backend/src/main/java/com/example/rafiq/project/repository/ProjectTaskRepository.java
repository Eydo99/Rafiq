package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {

    List<ProjectTask> findByProjectId(UUID projectId);

    long countByProjectId(UUID projectId);

    long countByProjectIdAndStatus(UUID projectId, ProjectTaskStatus status);
}
