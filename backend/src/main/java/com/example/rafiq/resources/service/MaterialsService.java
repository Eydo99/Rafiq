package com.example.rafiq.resources.service;

import com.example.rafiq.resources.api.MaterialItemResponse;
import com.example.rafiq.resources.persistence.MaterialRow;
import com.example.rafiq.resources.persistence.ResourceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaterialsService {

    private static final List<String> MATERIAL_KINDS = List.of("reference", "exam", "past-paper");

    private final ResourceRepository repository;

    public MaterialsService(ResourceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<MaterialItemResponse> list(UUID studentId, UUID courseId) {
        List<MaterialRow> rows =
                courseId == null
                        ? repository.findMaterials(studentId, MATERIAL_KINDS)
                        : repository.findMaterialsForCourse(studentId, courseId, MATERIAL_KINDS);
        return rows.stream()
                .map(
                        row ->
                                new MaterialItemResponse(
                                        row.getId().toString(),
                                        row.getKind(),
                                        row.getTitle(),
                                        row.getCourseName(),
                                        row.getResourceUrl()))
                .toList();
    }
}