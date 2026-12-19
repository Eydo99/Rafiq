package com.example.rafiq.resources.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResourceRepository extends JpaRepository<ResourceEntity, UUID> {

    @Query(
            value =
                    """
                    select r.id as "id", r.kind as "kind", r.title as "title",
                           c.name as "courseName", r.resource_url as "resourceUrl"
                    from resource r
                    join course c on c.id = r.course_id
                    join student_course sc on sc.course_id = r.course_id
                    where sc.user_id = :userId
                      and r.kind in (:kinds)
                    order by c.name, r.title, r.id
                    """,
            nativeQuery = true)
    List<MaterialRow> findMaterials(
            @Param("userId") UUID userId, @Param("kinds") Collection<String> kinds);

    @Query(
            value =
                    """
                    select r.id as "id", r.kind as "kind", r.title as "title",
                           c.name as "courseName", r.resource_url as "resourceUrl"
                    from resource r
                    join course c on c.id = r.course_id
                    join student_course sc on sc.course_id = r.course_id
                    where sc.user_id = :userId
                      and r.course_id = :courseId
                      and r.kind in (:kinds)
                    order by c.name, r.title, r.id
                    """,
            nativeQuery = true)
    List<MaterialRow> findMaterialsForCourse(
            @Param("userId") UUID userId,
            @Param("courseId") UUID courseId,
            @Param("kinds") Collection<String> kinds);
}