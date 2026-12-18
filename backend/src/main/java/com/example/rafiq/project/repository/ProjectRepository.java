package com.example.rafiq.project.repository;

import com.example.rafiq.project.entity.Project;
import com.example.rafiq.project.enums.ProjectStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

  @Query(value = "select exists (select 1 from course where id = :courseId)", nativeQuery = true)
  boolean courseExists(@Param("courseId") UUID courseId);

  @Query(value = "select code from course where id = :courseId", nativeQuery = true)
  Optional<String> findCourseCode(@Param("courseId") UUID courseId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select project from Project project where project.id = :projectId")
  Optional<Project> findForUpdate(@Param("projectId") UUID projectId);

  // return only projects where the given user has an ACCEPTED membership
  default List<Project> findAllByAcceptedMember(UUID userId) {
    return findAllByAcceptedMember(userId, null, null, false, null, Sort.unsorted());
  }

  // query supports case-insensitive title search, course filtering, a personal-only filter, status
  // filtering, and sorting
  @Query(
      """
      select project from Project project
      where exists (
          select member.id.projectId from ProjectMember member
          where member.id.projectId = project.id
            and member.id.userId = :userId
            and member.status = com.example.rafiq.project.enums.ProjectMemberStatus.ACCEPTED
      )
        /*locate returns a positive position when the title contains the text, 0 when it doesn’t, and 1 for an empty search.*/
        and locate(lower(coalesce(:search, '')), lower(project.title)) > 0
         /*. With a course ID, the project must belong to that course*/
        and (cast(:courseId as uuid) is null or project.courseId = :courseId)
        /*When personal only is true, only projects without a course pass.*/
        and (:personalOnly = false or project.courseId is null)
        /*the project must have that status. If you omit it, the project’s status is compared with itself, so the check passes.*/
        and project.status = coalesce(:status, project.status)
      """)
  List<Project> findAllByAcceptedMember(
      @Param("userId") UUID userId,
      @Param("search") String search,
      @Param("courseId") UUID courseId,
      @Param("personalOnly") boolean personalOnly,
      @Param("status") ProjectStatus status,
      Sort sort);
}
