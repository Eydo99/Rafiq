package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectDoc;
import com.example.rafiq.project.enums.ProjectDocTag;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectDocRepository extends JpaRepository<ProjectDoc, UUID> {

    List<ProjectDoc> findByProjectId(UUID projectId);

    List<ProjectDoc> findByProjectIdAndTag(UUID projectId, ProjectDocTag tag);

    Optional<ProjectDoc> findByIdAndProjectId(UUID id, UUID projectId);

    long countByProjectId(UUID projectId);
}
