package com.example.rafiq.resources.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs against the real PostgreSQL database with every Flyway migration applied. Each test rolls
 * back, so no data is left behind.
 */
@SpringBootTest
@Transactional
class ResourceRepositoryIntegrationTest {

    private static final List<String> KINDS = List.of("reference", "exam", "past-paper");

    @Autowired private ResourceRepository repository;
    @PersistenceContext private EntityManager entityManager;

    private UUID student;
    private UUID otherStudent;
    private UUID algorithms;
    private UUID databases;

    @BeforeEach
    void setUp() {
        student = insertUser("student");
        otherStudent = insertUser("other");
        algorithms = insertCourse("Algorithms");
        databases = insertCourse("Databases");
        enroll(student, algorithms);

        saveResource(algorithms, "reference", "Alpha reference", "https://example.com/alpha");
        saveResource(algorithms, "exam", "Beta exam", null);
        saveResource(algorithms, "past-paper", "Gamma past paper", "https://example.com/gamma");
        saveResource(algorithms, "sheet", "Delta sheet", null);
        saveResource(databases, "reference", "Epsilon reference", "https://example.com/epsilon");
        entityManager.flush();
    }

    @Test
    void listsOnlyMaterialKindsFromEnrolledCourses() {
        List<MaterialRow> rows = repository.findMaterials(student, KINDS);

        assertEquals(
                List.of("Alpha reference", "Beta exam", "Gamma past paper"),
                rows.stream().map(MaterialRow::getTitle).toList());
        assertEquals("Algorithms", rows.get(0).getCourseName());
        assertEquals("reference", rows.get(0).getKind());
        assertEquals("https://example.com/alpha", rows.get(0).getResourceUrl());
        assertNull(rows.get(1).getResourceUrl());
    }

    @Test
    void returnsNothingForAStudentWithoutEnrollments() {
        assertTrue(repository.findMaterials(otherStudent, KINDS).isEmpty());
    }

    @Test
    void limitsResultsToTheSelectedEnrolledCourse() {
        List<MaterialRow> rows = repository.findMaterialsForCourse(student, algorithms, KINDS);

        assertEquals(3, rows.size());
    }

    @Test
    void returnsNothingForACourseTheStudentIsNotEnrolledIn() {
        assertTrue(repository.findMaterialsForCourse(student, databases, KINDS).isEmpty());
    }

    @Test
    void returnsNothingForAnUnknownCourse() {
        assertTrue(repository.findMaterialsForCourse(student, UUID.randomUUID(), KINDS).isEmpty());
    }

    @Test
    void returnsOnlyTheRequestedKinds() {
        List<MaterialRow> rows = repository.findMaterials(student, List.of("exam"));

        assertEquals(List.of("Beta exam"), rows.stream().map(MaterialRow::getTitle).toList());
    }

    @Test
    void addsMaterialsOfAnotherCourseOnceTheStudentEnrolls() {
        enroll(student, databases);
        entityManager.flush();

        List<MaterialRow> rows = repository.findMaterials(student, KINDS);

        assertEquals(
                List.of("Alpha reference", "Beta exam", "Gamma past paper", "Epsilon reference"),
                rows.stream().map(MaterialRow::getTitle).toList());
    }

    @Test
    void databaseRejectsAnUnknownResourceKind() {
        assertThrows(
                DataIntegrityViolationException.class,
                () ->
                        repository.saveAndFlush(
                                new ResourceEntity(UUID.randomUUID(), algorithms, "podcast", "Bad kind", null)));
    }

    @Test
    void deletingACourseDeletesItsResourcesAndEnrollments() {
        entityManager
                .createNativeQuery("delete from course where id = :id")
                .setParameter("id", algorithms)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        assertEquals(0L, count("resource", "course_id", algorithms));
        assertEquals(0L, count("student_course", "course_id", algorithms));
    }

    private UUID insertUser(String label) {
        UUID id = UUID.randomUUID();
        String email = label + "-" + id + "@test.example";

        entityManager
                .createNativeQuery(
                        "insert into app_user (id, original_email, canonical_email, username)"
                                + " values (:id, :original, :canonical, :username)")
                .setParameter("id", id)
                .setParameter("original", email)
                .setParameter("canonical", email)
                .setParameter("username", label)
                .executeUpdate();

        return id;
    }

    private UUID insertCourse(String name) {
        UUID id = UUID.randomUUID();
        entityManager
                .createNativeQuery("insert into course (id, name) values (:id, :name)")
                .setParameter("id", id)
                .setParameter("name", name)
                .executeUpdate();
        return id;
    }

    private void enroll(UUID user, UUID course) {
        entityManager
                .createNativeQuery(
                        "insert into student_course (user_id, course_id) values (:user, :course)")
                .setParameter("user", user)
                .setParameter("course", course)
                .executeUpdate();
    }

    private void saveResource(UUID course, String kind, String title, String url) {
        repository.save(new ResourceEntity(UUID.randomUUID(), course, kind, title, url));
    }

    private long count(String table, String column, UUID id) {
        Number result =
                (Number)
                        entityManager
                                .createNativeQuery("select count(*) from " + table + " where " + column + " = :id")
                                .setParameter("id", id)
                                .getSingleResult();
        return result.longValue();
    }
}