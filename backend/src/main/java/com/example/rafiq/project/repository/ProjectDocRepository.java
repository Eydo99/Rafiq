package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectDoc;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectDocRepository extends JpaRepository<ProjectDoc, UUID> {

  List<ProjectDoc> findByProjectId(UUID projectId);

  long countByProjectId(UUID projectId);

  @Query(
      """
      select doc.projectId as projectId, count(doc) as docCount
      from ProjectDoc doc
      where doc.projectId in :projectIds
      group by doc.projectId
      """)
  List<DocCount> findDocCounts(@Param("projectIds") List<UUID> projectIds);

  interface DocCount {
    UUID getProjectId();

    long getDocCount();
  }
}
