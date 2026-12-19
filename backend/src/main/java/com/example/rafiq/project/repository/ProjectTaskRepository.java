package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectTask;
import com.example.rafiq.project.enums.ProjectTaskStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {

  List<ProjectTask> findByProjectId(UUID projectId);

  long countByProjectId(UUID projectId);

  long countByProjectIdAndStatus(UUID projectId, ProjectTaskStatus status);

  @Query(
      """
      select task.projectId as projectId, count(task) as totalTasks,
             sum(case when task.status = com.example.rafiq.project.enums.ProjectTaskStatus.DONE
                      then 1 else 0 end) as doneTasks
      from ProjectTask task
      where task.projectId in :projectIds
      group by task.projectId
      """)
  List<TaskCounts> findTaskCounts(@Param("projectIds") List<UUID> projectIds);

  interface TaskCounts {
    UUID getProjectId();

    long getTotalTasks();

    long getDoneTasks();
  }
}
