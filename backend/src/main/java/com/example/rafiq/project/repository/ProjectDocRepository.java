package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.ProjectDoc;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectDocRepository extends JpaRepository<ProjectDoc, UUID> {

    List<ProjectDoc> findByProjectId(UUID projectId);

    long countByProjectId(UUID projectId);
}
