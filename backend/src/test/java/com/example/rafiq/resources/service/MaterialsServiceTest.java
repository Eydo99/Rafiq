package com.example.rafiq.resources.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.resources.api.MaterialItemResponse;
import com.example.rafiq.resources.persistence.MaterialRow;
import com.example.rafiq.resources.persistence.ResourceRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MaterialsServiceTest {

    private static final UUID STUDENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID COURSE = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID RESOURCE = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final List<String> MATERIAL_KINDS = List.of("reference", "exam", "past-paper");

    private ResourceRepository repository;
    private MaterialsService service;

    @BeforeEach
    void setUp() {
        repository = mock(ResourceRepository.class);
        service = new MaterialsService(repository);
    }

    @Test
    void listsAllMaterialKindsWhenNoCourseIsSelected() {
        // Build the row BEFORE starting the repository stubbing.
        MaterialRow midterm =
                row(RESOURCE, "exam", "Midterm 2025", "Algorithms", "https://example.com/m");
        when(repository.findMaterials(STUDENT, MATERIAL_KINDS)).thenReturn(List.of(midterm));

        List<MaterialItemResponse> result = service.list(STUDENT, null);

        assertEquals(
                List.of(
                        new MaterialItemResponse(
                                RESOURCE.toString(),
                                "exam",
                                "Midterm 2025",
                                "Algorithms",
                                "https://example.com/m")),
                result);
        verify(repository).findMaterials(STUDENT, MATERIAL_KINDS);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void filtersByCourseWhenOneIsSelected() {
        MaterialRow textbook = row(RESOURCE, "reference", "Textbook", "Algorithms", null);
        when(repository.findMaterialsForCourse(STUDENT, COURSE, MATERIAL_KINDS))
                .thenReturn(List.of(textbook));

        List<MaterialItemResponse> result = service.list(STUDENT, COURSE);

        assertEquals(1, result.size());
        assertEquals("reference", result.get(0).kind());
        verify(repository).findMaterialsForCourse(STUDENT, COURSE, MATERIAL_KINDS);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsAnEmptyListWhenThereAreNoMaterials() {
        when(repository.findMaterialsForCourse(STUDENT, COURSE, MATERIAL_KINDS)).thenReturn(List.of());

        assertTrue(service.list(STUDENT, COURSE).isEmpty());
    }

    @Test
    void keepsAMissingLinkAsNull() {
        MaterialRow finalExam = row(RESOURCE, "past-paper", "Final 2024", "Algorithms", null);
        when(repository.findMaterials(STUDENT, MATERIAL_KINDS)).thenReturn(List.of(finalExam));

        assertNull(service.list(STUDENT, null).get(0).resourceUrl());
    }

    private static MaterialRow row(
            UUID id, String kind, String title, String courseName, String resourceUrl) {
        MaterialRow row = mock(MaterialRow.class);
        when(row.getId()).thenReturn(id);
        when(row.getKind()).thenReturn(kind);
        when(row.getTitle()).thenReturn(title);
        when(row.getCourseName()).thenReturn(courseName);
        when(row.getResourceUrl()).thenReturn(resourceUrl);
        return row;
    }
}
