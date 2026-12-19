package com.example.rafiq.planner.persistence;

import com.example.rafiq.planner.api.PlannerDtos.AcademicClassDto;
import com.example.rafiq.planner.api.PlannerDtos.AcademicTermDto;
import com.example.rafiq.planner.api.PlannerDtos.ClassCourseSummaryDto;
import com.example.rafiq.planner.api.PlannerDtos.ClassLeaderDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.SessionSeriesDto;
import com.example.rafiq.planner.api.PlannerDtos.TermBlackoutDto;
import com.example.rafiq.planner.service.PlannerEngine;
import com.example.rafiq.planner.service.PlannerEngine.SeriesBundle;
import com.example.rafiq.planner.service.PlannerEngine.SeriesVersionRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClassAutomationStore {
  private final JdbcClient jdbc;

  public ClassAutomationStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  // --- Academic Classes & Leaders ---

  public List<AcademicClassDto> listAcademicClassesForUser(UUID userId, Set<String> appRoles) {
    return loadAcademicClasses(userId, appRoles, null);
  }

  public Optional<AcademicClassDto> findAcademicClass(
      UUID classId, UUID userId, Set<String> appRoles) {
    if (classId == null) return Optional.empty();
    List<AcademicClassDto> matches = loadAcademicClasses(userId, appRoles, classId);
    return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
  }

  private record AcademicClassRow(
      UUID id,
      String name,
      String faculty,
      String academicYear,
      String joinCode,
      String status,
      boolean canManage) {}

  private List<AcademicClassDto> loadAcademicClasses(
      UUID userId, Set<String> appRoles, UUID onlyClassId) {
    boolean isAdmin = appRoles != null && appRoles.contains("ADMIN");
    List<AcademicClassRow> rows =
        jdbc.sql(
                """
                select ac.id, ac.name, ac.faculty, ac.academic_year, ac.join_code, ac.status,
                       (
                           :isAdmin
                           or exists (
                               select 1 from class_leader cl
                               where cl.class_id = ac.id and cl.user_id = :userId
                           )
                       ) as can_manage
                from academic_class ac
                where (cast(:classId as uuid) is null or ac.id = :classId)
                  and (
                      cast(:classId as uuid) is not null
                      or :isAdmin
                      or exists (
                          select 1 from class_leader cl
                          where cl.class_id = ac.id and cl.user_id = :userId
                      )
                      or exists (
                          select 1 from course c
                          join student_course sc on sc.course_id = c.id
                          where c.class_id = ac.id and sc.user_id = :userId
                      )
                      or exists (
                          select 1 from course c
                          join course_admin ca on ca.course_id = c.id
                          where c.class_id = ac.id and ca.user_id = :userId
                      )
                  )
                order by lower(ac.name), ac.id
                """)
            .param("isAdmin", isAdmin)
            .param("userId", userId)
            .param("classId", onlyClassId)
            .query(
                (rs, row) ->
                    new AcademicClassRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getString("faculty"),
                        rs.getString("academic_year"),
                        rs.getString("join_code"),
                        rs.getString("status"),
                        rs.getBoolean("can_manage")))
            .list();
    if (rows.isEmpty()) return List.of();

    List<UUID> classIds = rows.stream().map(AcademicClassRow::id).toList();
    Map<UUID, List<ClassLeaderDto>> leadersByClass = loadLeadersByClass(classIds);
    Map<UUID, List<ClassCourseSummaryDto>> coursesByClass = loadCoursesByClass(classIds);
    Map<UUID, AcademicTermDto> activeTerms = loadActiveTermsForClasses(classIds);

    List<AcademicClassDto> out = new ArrayList<>(rows.size());
    for (AcademicClassRow row : rows) {
      out.add(
          new AcademicClassDto(
              row.id(),
              row.name(),
              row.faculty(),
              row.academicYear(),
              row.joinCode(),
              row.status(),
              row.canManage(),
              leadersByClass.getOrDefault(row.id(), List.of()),
              coursesByClass.getOrDefault(row.id(), List.of()),
              activeTerms.get(row.id())));
    }
    return out;
  }

  private Map<UUID, List<ClassLeaderDto>> loadLeadersByClass(Collection<UUID> classIds) {
    if (classIds.isEmpty()) return Map.of();
    Map<UUID, List<ClassLeaderDto>> out = new HashMap<>();
    jdbc.sql(
            """
            select cl.class_id, cl.user_id, u.username, cl.role
            from class_leader cl
            join app_user u on u.id = cl.user_id
            where cl.class_id in (:classIds)
            order by cl.class_id, cl.role desc, lower(u.username)
            """)
        .param("classIds", classIds)
        .query(
            (rs, row) -> {
              UUID classId = rs.getObject("class_id", UUID.class);
              out.computeIfAbsent(classId, key -> new ArrayList<>())
                  .add(
                      new ClassLeaderDto(
                          rs.getObject("user_id", UUID.class),
                          rs.getString("username"),
                          rs.getString("role")));
              return null;
            })
        .list();
    return out;
  }

  private Map<UUID, List<ClassCourseSummaryDto>> loadCoursesByClass(Collection<UUID> classIds) {
    if (classIds.isEmpty()) return Map.of();
    Map<UUID, List<ClassCourseSummaryDto>> out = new HashMap<>();
    jdbc.sql(
            """
            select id, class_id, name, code, status
            from course
            where class_id in (:classIds)
            order by class_id, lower(name), id
            """)
        .param("classIds", classIds)
        .query(
            (rs, row) -> {
              UUID classId = rs.getObject("class_id", UUID.class);
              out.computeIfAbsent(classId, key -> new ArrayList<>())
                  .add(
                      new ClassCourseSummaryDto(
                          rs.getObject("id", UUID.class),
                          rs.getString("name"),
                          rs.getString("code"),
                          rs.getString("status")));
              return null;
            })
        .list();
    return out;
  }

  private Map<UUID, AcademicTermDto> loadActiveTermsForClasses(Collection<UUID> classIds) {
    if (classIds.isEmpty()) return Map.of();
    record TermBase(
        UUID id,
        UUID classId,
        String name,
        LocalDate startsOn,
        LocalDate endsOn,
        short weekStartDay,
        String timezone,
        boolean active) {}
    List<TermBase> bases =
        jdbc.sql(
                """
                select id, class_id, name, starts_on, ends_on, week_start_day, timezone, is_active
                from academic_term
                where class_id in (:classIds) and is_active
                order by class_id, starts_on desc, id
                """)
            .param("classIds", classIds)
            .query(
                (rs, row) ->
                    new TermBase(
                        rs.getObject("id", UUID.class),
                        rs.getObject("class_id", UUID.class),
                        rs.getString("name"),
                        rs.getObject("starts_on", LocalDate.class),
                        rs.getObject("ends_on", LocalDate.class),
                        rs.getShort("week_start_day"),
                        rs.getString("timezone"),
                        rs.getBoolean("is_active")))
            .list();
    if (bases.isEmpty()) return Map.of();

    Map<UUID, TermBase> firstByClass = new LinkedHashMap<>();
    for (TermBase base : bases) {
      firstByClass.putIfAbsent(base.classId(), base);
    }
    List<UUID> termIds = firstByClass.values().stream().map(TermBase::id).toList();
    Map<UUID, List<TermBlackoutDto>> blackoutsByTerm = loadBlackoutsByTerm(termIds);
    Map<UUID, AcademicTermDto> out = new HashMap<>();
    for (TermBase base : firstByClass.values()) {
      out.put(
          base.classId(),
          new AcademicTermDto(
              base.id(),
              base.classId(),
              base.name(),
              base.startsOn(),
              base.endsOn(),
              base.weekStartDay(),
              base.timezone(),
              base.active(),
              blackoutsByTerm.getOrDefault(base.id(), List.of())));
    }
    return out;
  }

  private Map<UUID, List<TermBlackoutDto>> loadBlackoutsByTerm(Collection<UUID> termIds) {
    if (termIds.isEmpty()) return Map.of();
    Map<UUID, List<TermBlackoutDto>> out = new HashMap<>();
    jdbc.sql(
            """
            select id, term_id, from_date, to_date, kind, label, shift_minutes,
                   duration_scale_pct, time_shift_json
            from term_blackout
            where term_id in (:termIds)
            order by term_id, from_date, id
            """)
        .param("termIds", termIds)
        .query(
            (rs, row) -> {
              TermBlackoutDto blackout = mapBlackout(rs);
              out.computeIfAbsent(blackout.termId(), key -> new ArrayList<>()).add(blackout);
              return blackout;
            })
        .list();
    return out;
  }

  public boolean canManageAcademicClass(UUID userId, Set<String> appRoles, UUID classId) {
    if (appRoles != null && appRoles.contains("ADMIN")) return true;
    return Boolean.TRUE.equals(
        jdbc.sql(
                """
                select exists (
                    select 1 from class_leader where class_id = :classId and user_id = :userId
                )
                """)
            .param("classId", classId)
            .param("userId", userId)
            .query(Boolean.class)
            .single());
  }

  public AcademicClassDto createAcademicClass(
      UUID creatorId,
      Set<String> appRoles,
      String name,
      String faculty,
      String academicYear,
      String joinCode,
      String status) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into academic_class (id, name, faculty, academic_year, join_code, status, created_by)
            values (:id, :name, cast(:faculty as text), cast(:academicYear as text),
                    cast(:joinCode as text), :status, :createdBy)
            """)
        .param("id", id)
        .param("name", name)
        .param("faculty", faculty)
        .param("academicYear", academicYear)
        .param("joinCode", joinCode)
        .param("status", status)
        .param("createdBy", creatorId)
        .update();
    jdbc.sql(
            """
            insert into class_leader (class_id, user_id, role)
            values (:classId, :userId, 'LEADER')
            on conflict (class_id, user_id) do nothing
            """)
        .param("classId", id)
        .param("userId", creatorId)
        .update();
    return findAcademicClass(id, creatorId, appRoles).orElseThrow();
  }

  public List<ClassLeaderDto> listClassLeaders(UUID classId) {
    return jdbc.sql(
            """
            select cl.user_id, u.username, cl.role
            from class_leader cl
            join app_user u on u.id = cl.user_id
            where cl.class_id = :classId
            order by cl.role desc, lower(u.username)
            """)
        .param("classId", classId)
        .query(
            (rs, row) ->
                new ClassLeaderDto(
                    rs.getObject("user_id", UUID.class),
                    rs.getString("username"),
                    rs.getString("role")))
        .list();
  }

  public Optional<UUID> findUserIdByUsernameOrEmail(String raw) {
    if (raw == null || raw.isBlank()) return Optional.empty();
    String key = raw.strip().toLowerCase();
    return jdbc.sql(
            """
            select id from app_user
            where lower(username) = :key or lower(canonical_email) = :key or lower(original_email) = :key
            limit 1
            """)
        .param("key", key)
        .query(UUID.class)
        .optional();
  }

  public void upsertClassLeader(UUID classId, UUID userId, String role) {
    jdbc.sql(
            """
            insert into class_leader (class_id, user_id, role)
            values (:classId, :userId, :role)
            on conflict (class_id, user_id) do update set role = excluded.role
            """)
        .param("classId", classId)
        .param("userId", userId)
        .param("role", role)
        .update();
  }

  public boolean attachCourseToClass(UUID classId, UUID courseId) {
    return jdbc.sql("update course set class_id = :classId where id = :courseId")
            .param("classId", classId)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  public List<ClassCourseSummaryDto> listClassCourses(UUID classId) {
    return jdbc.sql(
            """
            select id, name, code, status
            from course
            where class_id = :classId
            order by lower(name), id
            """)
        .param("classId", classId)
        .query(
            (rs, row) ->
                new ClassCourseSummaryDto(
                    rs.getObject("id", UUID.class),
                    rs.getString("name"),
                    rs.getString("code"),
                    rs.getString("status")))
        .list();
  }

  // --- Terms & Blackouts ---

  public List<AcademicTermDto> listTerms(UUID classId) {
    record TermBase(
        UUID id,
        UUID classId,
        String name,
        LocalDate startsOn,
        LocalDate endsOn,
        short weekStartDay,
        String timezone,
        boolean active) {}
    List<TermBase> bases =
        jdbc.sql(
                """
                select id, class_id, name, starts_on, ends_on, week_start_day, timezone, is_active
                from academic_term
                where class_id = :classId
                order by is_active desc, starts_on desc, id
                """)
            .param("classId", classId)
            .query(
                (rs, row) ->
                    new TermBase(
                        rs.getObject("id", UUID.class),
                        rs.getObject("class_id", UUID.class),
                        rs.getString("name"),
                        rs.getObject("starts_on", LocalDate.class),
                        rs.getObject("ends_on", LocalDate.class),
                        rs.getShort("week_start_day"),
                        rs.getString("timezone"),
                        rs.getBoolean("is_active")))
            .list();
    if (bases.isEmpty()) return List.of();
    Map<UUID, List<TermBlackoutDto>> blackoutsByTerm =
        loadBlackoutsByTerm(bases.stream().map(TermBase::id).toList());
    List<AcademicTermDto> out = new ArrayList<>(bases.size());
    for (TermBase term : bases) {
      out.add(
          new AcademicTermDto(
              term.id(),
              term.classId(),
              term.name(),
              term.startsOn(),
              term.endsOn(),
              term.weekStartDay(),
              term.timezone(),
              term.active(),
              blackoutsByTerm.getOrDefault(term.id(), List.of())));
    }
    return out;
  }

  public Optional<AcademicTermDto> findActiveTerm(UUID classId) {
    if (classId == null) return Optional.empty();
    return jdbc.sql(
            """
            select id, class_id, name, starts_on, ends_on, week_start_day, timezone, is_active
            from academic_term
            where class_id = :classId and is_active
            order by starts_on desc, id
            limit 1
            """)
        .param("classId", classId)
        .query((rs, row) -> mapTerm(rs, listBlackouts(rs.getObject("id", UUID.class))))
        .optional();
  }

  public Optional<AcademicTermDto> findTerm(UUID termId) {
    return jdbc.sql(
            """
            select id, class_id, name, starts_on, ends_on, week_start_day, timezone, is_active
            from academic_term
            where id = :termId
            """)
        .param("termId", termId)
        .query((rs, row) -> mapTerm(rs, listBlackouts(rs.getObject("id", UUID.class))))
        .optional();
  }

  public AcademicTermDto createTerm(
      UUID classId,
      String name,
      LocalDate startsOn,
      LocalDate endsOn,
      short weekStartDay,
      String timezone,
      boolean active) {
    UUID id = UUID.randomUUID();
    if (active) {
      jdbc.sql("update academic_term set is_active = false where class_id = :classId")
          .param("classId", classId)
          .update();
    }
    jdbc.sql(
            """
            insert into academic_term
              (id, class_id, name, starts_on, ends_on, week_start_day, timezone, is_active)
            values (:id, :classId, :name, :startsOn, :endsOn, :weekStartDay, :timezone, :active)
            """)
        .param("id", id)
        .param("classId", classId)
        .param("name", name)
        .param("startsOn", startsOn)
        .param("endsOn", endsOn)
        .param("weekStartDay", weekStartDay)
        .param("timezone", timezone)
        .param("active", active)
        .update();
    return findTerm(id).orElseThrow();
  }

  public Optional<AcademicTermDto> updateTerm(
      UUID classId,
      UUID termId,
      String name,
      LocalDate startsOn,
      LocalDate endsOn,
      short weekStartDay,
      String timezone,
      boolean active) {
    if (active) {
      jdbc.sql(
              "update academic_term set is_active = false where class_id = :classId and id <> :termId")
          .param("classId", classId)
          .param("termId", termId)
          .update();
    }
    int updated =
        jdbc.sql(
                """
                update academic_term
                set name = :name,
                    starts_on = :startsOn,
                    ends_on = :endsOn,
                    week_start_day = :weekStartDay,
                    timezone = :timezone,
                    is_active = :active,
                    updated_at = clock_timestamp()
                where id = :termId and class_id = :classId
                """)
            .param("name", name)
            .param("startsOn", startsOn)
            .param("endsOn", endsOn)
            .param("weekStartDay", weekStartDay)
            .param("timezone", timezone)
            .param("active", active)
            .param("termId", termId)
            .param("classId", classId)
            .update();
    return updated > 0 ? findTerm(termId) : Optional.empty();
  }

  public List<TermBlackoutDto> listBlackouts(UUID termId) {
    return jdbc.sql(
            """
            select id, term_id, from_date, to_date, kind, label, shift_minutes,
                   duration_scale_pct, time_shift_json
            from term_blackout
            where term_id = :termId
            order by from_date, id
            """)
        .param("termId", termId)
        .query((rs, row) -> mapBlackout(rs))
        .list();
  }

  public TermBlackoutDto createBlackout(
      UUID termId,
      LocalDate fromDate,
      LocalDate toDate,
      String kind,
      String label,
      int shiftMinutes,
      int durationScalePct,
      String timeShiftJson) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into term_blackout
              (id, term_id, from_date, to_date, kind, label, shift_minutes, duration_scale_pct, time_shift_json)
            values (:id, :termId, :fromDate, :toDate, :kind, :label, :shiftMinutes, :durationScalePct, cast(:timeShiftJson as text))
            """)
        .param("id", id)
        .param("termId", termId)
        .param("fromDate", fromDate)
        .param("toDate", toDate)
        .param("kind", kind)
        .param("label", label)
        .param("shiftMinutes", shiftMinutes)
        .param("durationScalePct", durationScalePct)
        .param("timeShiftJson", timeShiftJson)
        .update();
    return jdbc.sql(
            """
            select id, term_id, from_date, to_date, kind, label, shift_minutes,
                   duration_scale_pct, time_shift_json
            from term_blackout where id = :id
            """)
        .param("id", id)
        .query((rs, row) -> mapBlackout(rs))
        .single();
  }

  public boolean deleteBlackout(UUID termId, UUID blackoutId) {
    return jdbc.sql("delete from term_blackout where id = :id and term_id = :termId")
            .param("id", blackoutId)
            .param("termId", termId)
            .update()
        > 0;
  }

  // --- Session Series, Versions & Exceptions ---

  public List<SessionSeriesDto> listCourseSeries(UUID courseId, boolean includeDrafts) {
    List<SessionSeriesDto> items =
        jdbc.sql(
                """
                select s.id, s.course_id, c.name as course_name, c.code as course_code,
                       s.session_type, s.title, s.instructor, s.location, s.room, s.online_url,
                       s.day_of_week, s.start_time, s.end_time, s.timezone, s.week_pattern,
                       s.custom_weeks, s.color, s.status, s.version, s.linked_resource_id,
                       s.valid_from, s.valid_until, s.updated_at
                from class_session_series s
                join course c on c.id = s.course_id
                where s.course_id = :courseId
                  and (:includeDrafts or s.status = 'published')
                order by s.day_of_week, s.start_time, s.id
                """)
            .param("courseId", courseId)
            .param("includeDrafts", includeDrafts)
            .query((rs, row) -> mapSeries(rs, List.of()))
            .list();
    return attachExceptions(items);
  }

  public List<SessionSeriesDto> listClassSeries(UUID classId, boolean includeDrafts) {
    List<SessionSeriesDto> items =
        jdbc.sql(
                """
                select s.id, s.course_id, c.name as course_name, c.code as course_code,
                       s.session_type, s.title, s.instructor, s.location, s.room, s.online_url,
                       s.day_of_week, s.start_time, s.end_time, s.timezone, s.week_pattern,
                       s.custom_weeks, s.color, s.status, s.version, s.linked_resource_id,
                       s.valid_from, s.valid_until, s.updated_at
                from class_session_series s
                join course c on c.id = s.course_id
                where c.class_id = :classId
                  and (:includeDrafts or s.status = 'published')
                order by s.day_of_week, s.start_time, s.id
                """)
            .param("classId", classId)
            .param("includeDrafts", includeDrafts)
            .query((rs, row) -> mapSeries(rs, List.of()))
            .list();
    return attachExceptions(items);
  }

  public Optional<SessionSeriesDto> findSeries(UUID courseId, UUID seriesId) {
    return jdbc.sql(
            """
            select s.id, s.course_id, c.name as course_name, c.code as course_code,
                   s.session_type, s.title, s.instructor, s.location, s.room, s.online_url,
                   s.day_of_week, s.start_time, s.end_time, s.timezone, s.week_pattern,
                   s.custom_weeks, s.color, s.status, s.version, s.linked_resource_id,
                   s.valid_from, s.valid_until, s.updated_at
            from class_session_series s
            join course c on c.id = s.course_id
            where s.id = :seriesId and (cast(:courseId as uuid) is null or s.course_id = :courseId)
            """)
        .param("seriesId", seriesId)
        .param("courseId", courseId)
        .query((rs, row) -> mapSeries(rs, listExceptions(rs.getObject("id", UUID.class))))
        .optional();
  }

  public SessionSeriesDto createSeries(
      UUID courseId,
      UUID createdBy,
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      String status,
      UUID linkedResourceId,
      LocalDate validFrom,
      LocalDate validUntil) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into class_session_series
              (id, course_id, session_type, title, instructor, location, room, online_url,
               day_of_week, start_time, end_time, timezone, week_pattern, custom_weeks,
               color, status, version, linked_resource_id, valid_from, valid_until, created_by)
            values
              (:id, :courseId, :sessionType, :title, cast(:instructor as text),
               cast(:location as text), cast(:room as text), cast(:onlineUrl as text),
               :dayOfWeek, :startTime, :endTime, :timezone, :weekPattern, cast(:customWeeks as text),
               cast(:color as text), :status, 1, cast(:linkedResourceId as uuid),
               :validFrom, cast(:validUntil as date), :createdBy)
            """)
        .param("id", id)
        .param("courseId", courseId)
        .param("sessionType", sessionType)
        .param("title", title)
        .param("instructor", instructor)
        .param("location", location)
        .param("room", room)
        .param("onlineUrl", onlineUrl)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("weekPattern", weekPattern)
        .param("customWeeks", customWeeks)
        .param("color", color)
        .param("status", status)
        .param("linkedResourceId", linkedResourceId)
        .param("validFrom", validFrom)
        .param("validUntil", validUntil)
        .param("createdBy", createdBy)
        .update();

    insertVersionRow(
        id,
        1,
        validFrom,
        validUntil,
        sessionType,
        title,
        instructor,
        location,
        room,
        onlineUrl,
        dayOfWeek,
        startTime,
        endTime,
        timezone,
        weekPattern,
        customWeeks,
        color,
        linkedResourceId);
    return findSeries(courseId, id).orElseThrow();
  }

  public Optional<SessionSeriesDto> updateSeriesVersioned(
      UUID courseId,
      UUID seriesId,
      int currentVersion,
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      String status,
      UUID linkedResourceId,
      LocalDate validFrom,
      LocalDate validUntil,
      LocalDate effectiveFrom) {
    int nextVersion = currentVersion + 1;
    // Close any prior version overlapping effectiveFrom so past occurrences keep their old schedule
    if (effectiveFrom != null && effectiveFrom.isAfter(validFrom)) {
      jdbc.sql(
              """
              update class_session_version
              set effective_until = :dayBefore
              where series_id = :seriesId
                and effective_from < :effectiveFrom
                and (effective_until is null or effective_until >= :effectiveFrom)
              """)
          .param("dayBefore", effectiveFrom.minusDays(1))
          .param("seriesId", seriesId)
          .param("effectiveFrom", effectiveFrom)
          .update();
    } else {
      // Whole-series edit replaces versions starting on or after validFrom
      jdbc.sql("delete from class_session_version where series_id = :seriesId")
          .param("seriesId", seriesId)
          .update();
      nextVersion = 1;
    }

    int updated =
        jdbc.sql(
                """
                update class_session_series
                set session_type = :sessionType,
                    title = :title,
                    instructor = cast(:instructor as text),
                    location = cast(:location as text),
                    room = cast(:room as text),
                    online_url = cast(:onlineUrl as text),
                    day_of_week = :dayOfWeek,
                    start_time = :startTime,
                    end_time = :endTime,
                    timezone = :timezone,
                    week_pattern = :weekPattern,
                    custom_weeks = cast(:customWeeks as text),
                    color = cast(:color as text),
                    status = :status,
                    version = :nextVersion,
                    linked_resource_id = cast(:linkedResourceId as uuid),
                    valid_from = :validFrom,
                    valid_until = cast(:validUntil as date),
                    updated_at = clock_timestamp()
                where id = :seriesId and course_id = :courseId
                """)
            .param("sessionType", sessionType)
            .param("title", title)
            .param("instructor", instructor)
            .param("location", location)
            .param("room", room)
            .param("onlineUrl", onlineUrl)
            .param("dayOfWeek", dayOfWeek)
            .param("startTime", Time.valueOf(startTime))
            .param("endTime", Time.valueOf(endTime))
            .param("timezone", timezone)
            .param("weekPattern", weekPattern)
            .param("customWeeks", customWeeks)
            .param("color", color)
            .param("status", status)
            .param("nextVersion", nextVersion)
            .param("linkedResourceId", linkedResourceId)
            .param("validFrom", validFrom)
            .param("validUntil", validUntil)
            .param("seriesId", seriesId)
            .param("courseId", courseId)
            .update();
    if (updated == 0) return Optional.empty();

    LocalDate verStart =
        effectiveFrom != null && effectiveFrom.isAfter(validFrom) ? effectiveFrom : validFrom;
    insertVersionRow(
        seriesId,
        nextVersion,
        verStart,
        validUntil,
        sessionType,
        title,
        instructor,
        location,
        room,
        onlineUrl,
        dayOfWeek,
        startTime,
        endTime,
        timezone,
        weekPattern,
        customWeeks,
        color,
        linkedResourceId);
    return findSeries(courseId, seriesId);
  }

  public boolean deleteSeries(UUID courseId, UUID seriesId) {
    jdbc.sql("delete from course_lecture_schedule where id = :seriesId and course_id = :courseId")
        .param("seriesId", seriesId)
        .param("courseId", courseId)
        .update();
    return jdbc.sql("delete from class_session_series where id = :seriesId and course_id = :courseId")
            .param("seriesId", seriesId)
            .param("courseId", courseId)
            .update()
        > 0;
  }

  public int publishDraftsForClass(UUID classId, UUID optionalCourseId) {
    return jdbc.sql(
            """
            update class_session_series s
            set status = 'published', updated_at = clock_timestamp()
            from course c
            where c.id = s.course_id
              and c.class_id = :classId
              and (cast(:courseId as uuid) is null or s.course_id = :courseId)
              and s.status = 'draft'
            """)
        .param("classId", classId)
        .param("courseId", optionalCourseId)
        .update();
  }

  public int publishDraftsForCourse(UUID courseId) {
    return jdbc.sql(
            """
            update class_session_series
            set status = 'published', updated_at = clock_timestamp()
            where course_id = :courseId and status = 'draft'
            """)
        .param("courseId", courseId)
        .update();
  }

  public List<SessionExceptionDto> listExceptions(UUID seriesId) {
    return jdbc.sql(
            """
            select id, series_id, original_date, action, new_date, new_start_time, new_end_time,
                   new_location, new_room, new_online_url, new_instructor, reason, updated_at
            from session_exception
            where series_id = :seriesId
            order by original_date, id
            """)
        .param("seriesId", seriesId)
        .query((rs, row) -> mapException(rs))
        .list();
  }

  public SessionExceptionDto upsertException(
      UUID seriesId,
      UUID actorId,
      LocalDate originalDate,
      String action,
      LocalDate newDate,
      LocalTime newStartTime,
      LocalTime newEndTime,
      String newLocation,
      String newRoom,
      String newOnlineUrl,
      String newInstructor,
      String reason) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            """
            insert into session_exception
              (id, series_id, original_date, action, new_date, new_start_time, new_end_time,
               new_location, new_room, new_online_url, new_instructor, reason, created_by, updated_at)
            values
              (:id, :seriesId, :originalDate, :action, cast(:newDate as date),
               cast(:newStartTime as time), cast(:newEndTime as time),
               cast(:newLocation as text), cast(:newRoom as text),
               cast(:newOnlineUrl as text), cast(:newInstructor as text),
               cast(:reason as text), :createdBy, clock_timestamp())
            on conflict (series_id, original_date) do update
              set action = excluded.action,
                  new_date = excluded.new_date,
                  new_start_time = excluded.new_start_time,
                  new_end_time = excluded.new_end_time,
                  new_location = excluded.new_location,
                  new_room = excluded.new_room,
                  new_online_url = excluded.new_online_url,
                  new_instructor = excluded.new_instructor,
                  reason = excluded.reason,
                  updated_at = clock_timestamp()
            """)
        .param("id", id)
        .param("seriesId", seriesId)
        .param("originalDate", originalDate)
        .param("action", action)
        .param("newDate", newDate)
        .param("newStartTime", newStartTime != null ? Time.valueOf(newStartTime) : null)
        .param("newEndTime", newEndTime != null ? Time.valueOf(newEndTime) : null)
        .param("newLocation", newLocation)
        .param("newRoom", newRoom)
        .param("newOnlineUrl", newOnlineUrl)
        .param("newInstructor", newInstructor)
        .param("reason", reason)
        .param("createdBy", actorId)
        .update();
    return jdbc.sql(
            """
            select id, series_id, original_date, action, new_date, new_start_time, new_end_time,
                   new_location, new_room, new_online_url, new_instructor, reason, updated_at
            from session_exception
            where series_id = :seriesId and original_date = :originalDate
            """)
        .param("seriesId", seriesId)
        .param("originalDate", originalDate)
        .query((rs, row) -> mapException(rs))
        .single();
  }

  public boolean deleteException(UUID seriesId, UUID exceptionId) {
    return jdbc.sql(
                "delete from session_exception where id = :exceptionId and series_id = :seriesId")
            .param("exceptionId", exceptionId)
            .param("seriesId", seriesId)
            .update()
        > 0;
  }

  // --- Batched expansion bundles for student calendar & leader preview ---

  public List<SeriesBundle> loadStudentSeriesBundles(UUID studentId, UUID courseId) {
    List<SeriesHeader> headers =
        jdbc.sql(
                """
                select s.id, s.course_id, c.name as course_name, c.code as course_code,
                       c.class_id, ac.name as class_name, s.status, s.valid_from, s.valid_until
                from class_session_series s
                join course c on c.id = s.course_id
                join student_course sc on sc.course_id = s.course_id and sc.user_id = :student
                left join academic_class ac on ac.id = c.class_id
                where s.status = 'published'
                  and (cast(:courseId as uuid) is null or s.course_id = :courseId)
                order by s.course_id, s.day_of_week, s.start_time, s.id
                """)
            .param("student", studentId)
            .param("courseId", courseId)
            .query((rs, row) -> mapHeader(rs))
            .list();
    return hydrateBundles(headers);
  }

  public List<SeriesBundle> loadClassPreviewBundles(UUID classId, UUID optionalCourseId) {
    List<SeriesHeader> headers =
        jdbc.sql(
                """
                select s.id, s.course_id, c.name as course_name, c.code as course_code,
                       c.class_id, ac.name as class_name, s.status, s.valid_from, s.valid_until
                from class_session_series s
                join course c on c.id = s.course_id
                left join academic_class ac on ac.id = c.class_id
                where c.class_id = :classId
                  and (cast(:courseId as uuid) is null or s.course_id = :courseId)
                order by s.course_id, s.day_of_week, s.start_time, s.id
                """)
            .param("classId", classId)
            .param("courseId", optionalCourseId)
            .query((rs, row) -> mapHeader(rs))
            .list();
    return hydrateBundles(headers);
  }

  private record SeriesHeader(
      UUID id,
      UUID courseId,
      String courseName,
      String courseCode,
      UUID classId,
      String className,
      String status,
      LocalDate validFrom,
      LocalDate validUntil) {}

  private List<SeriesBundle> hydrateBundles(List<SeriesHeader> headers) {
    if (headers.isEmpty()) return List.of();
    List<UUID> seriesIds = headers.stream().map(SeriesHeader::id).toList();
    List<UUID> classIds =
        headers.stream().map(SeriesHeader::classId).filter(java.util.Objects::nonNull).distinct().toList();
    Map<UUID, List<SeriesVersionRow>> versionsBySeries = loadVersionsBySeries(seriesIds);
    Map<UUID, List<SessionExceptionDto>> exceptionsBySeries = loadExceptionsBySeries(seriesIds);
    Map<UUID, AcademicTermDto> activeTerms = loadActiveTermsForClasses(classIds);
    List<SeriesBundle> out = new ArrayList<>(headers.size());
    for (SeriesHeader h : headers) {
      out.add(
          new SeriesBundle(
              h.id(),
              h.courseId(),
              h.courseName(),
              h.courseCode(),
              h.classId(),
              h.className(),
              h.status(),
              h.validFrom(),
              h.validUntil(),
              versionsBySeries.getOrDefault(h.id(), List.of()),
              exceptionsBySeries.getOrDefault(h.id(), List.of()),
              h.classId() != null ? activeTerms.get(h.classId()) : null));
    }
    return out;
  }

  private Map<UUID, List<SeriesVersionRow>> loadVersionsBySeries(Collection<UUID> seriesIds) {
    if (seriesIds.isEmpty()) return Map.of();
    Map<UUID, List<SeriesVersionRow>> out = new HashMap<>();
    jdbc.sql(
            """
            select series_id, version, effective_from, effective_until, session_type, title,
                   instructor, location, room, online_url, day_of_week, start_time, end_time,
                   timezone, week_pattern, custom_weeks, color, linked_resource_id
            from class_session_version
            where series_id in (:seriesIds)
            order by series_id, version desc
            """)
        .param("seriesIds", seriesIds)
        .query(
            (rs, row) -> {
              SeriesVersionRow version =
                  new SeriesVersionRow(
                      rs.getObject("series_id", UUID.class),
                      rs.getInt("version"),
                      rs.getObject("effective_from", LocalDate.class),
                      rs.getObject("effective_until", LocalDate.class),
                      rs.getString("session_type"),
                      rs.getString("title"),
                      rs.getString("instructor"),
                      rs.getString("location"),
                      rs.getString("room"),
                      rs.getString("online_url"),
                      rs.getInt("day_of_week"),
                      rs.getTime("start_time").toLocalTime(),
                      rs.getTime("end_time").toLocalTime(),
                      PlannerEngine.safeZone(rs.getString("timezone")),
                      rs.getString("week_pattern"),
                      rs.getString("custom_weeks"),
                      rs.getString("color"),
                      rs.getObject("linked_resource_id", UUID.class));
              out.computeIfAbsent(version.seriesId(), key -> new ArrayList<>()).add(version);
              return version;
            })
        .list();
    return out;
  }

  private Map<UUID, List<SessionExceptionDto>> loadExceptionsBySeries(Collection<UUID> seriesIds) {
    if (seriesIds.isEmpty()) return Map.of();
    Map<UUID, List<SessionExceptionDto>> out = new HashMap<>();
    jdbc.sql(
            """
            select id, series_id, original_date, action, new_date, new_start_time, new_end_time,
                   new_location, new_room, new_online_url, new_instructor, reason, updated_at
            from session_exception
            where series_id in (:seriesIds)
            order by series_id, original_date, id
            """)
        .param("seriesIds", seriesIds)
        .query(
            (rs, row) -> {
              SessionExceptionDto exception = mapException(rs);
              out.computeIfAbsent(exception.seriesId(), key -> new ArrayList<>()).add(exception);
              return exception;
            })
        .list();
    return out;
  }

  private void insertVersionRow(
      UUID seriesId,
      int version,
      LocalDate effectiveFrom,
      LocalDate effectiveUntil,
      String sessionType,
      String title,
      String instructor,
      String location,
      String room,
      String onlineUrl,
      int dayOfWeek,
      LocalTime startTime,
      LocalTime endTime,
      String timezone,
      String weekPattern,
      String customWeeks,
      String color,
      UUID linkedResourceId) {
    jdbc.sql(
            """
            insert into class_session_version
              (series_id, version, effective_from, effective_until, session_type, title,
               instructor, location, room, online_url, day_of_week, start_time, end_time,
               timezone, week_pattern, custom_weeks, color, linked_resource_id)
            values
              (:seriesId, :version, :effectiveFrom, cast(:effectiveUntil as date),
               :sessionType, :title, cast(:instructor as text), cast(:location as text),
               cast(:room as text), cast(:onlineUrl as text), :dayOfWeek, :startTime, :endTime,
               :timezone, :weekPattern, cast(:customWeeks as text), cast(:color as text),
               cast(:linkedResourceId as uuid))
            """)
        .param("seriesId", seriesId)
        .param("version", version)
        .param("effectiveFrom", effectiveFrom)
        .param("effectiveUntil", effectiveUntil)
        .param("sessionType", sessionType)
        .param("title", title)
        .param("instructor", instructor)
        .param("location", location)
        .param("room", room)
        .param("onlineUrl", onlineUrl)
        .param("dayOfWeek", dayOfWeek)
        .param("startTime", Time.valueOf(startTime))
        .param("endTime", Time.valueOf(endTime))
        .param("timezone", timezone)
        .param("weekPattern", weekPattern)
        .param("customWeeks", customWeeks)
        .param("color", color)
        .param("linkedResourceId", linkedResourceId)
        .update();
  }

  private List<SessionSeriesDto> attachExceptions(List<SessionSeriesDto> items) {
    if (items.isEmpty()) return items;
    Map<UUID, List<SessionExceptionDto>> bySeries =
        loadExceptionsBySeries(items.stream().map(SessionSeriesDto::id).distinct().toList());
    List<SessionSeriesDto> out = new ArrayList<>(items.size());
    for (SessionSeriesDto s : items) {
      out.add(
          new SessionSeriesDto(
              s.id(),
              s.courseId(),
              s.courseName(),
              s.courseCode(),
              s.sessionType(),
              s.title(),
              s.instructor(),
              s.location(),
              s.room(),
              s.onlineUrl(),
              s.dayOfWeek(),
              s.startTime(),
              s.endTime(),
              s.timezone(),
              s.weekPattern(),
              s.customWeeks(),
              s.color(),
              s.status(),
              s.version(),
              s.linkedResourceId(),
              s.validFrom(),
              s.validUntil(),
              s.updatedAt(),
              bySeries.getOrDefault(s.id(), List.of())));
    }
    return out;
  }

  private static SeriesHeader mapHeader(ResultSet rs) throws SQLException {
    return new SeriesHeader(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getString("course_code"),
        rs.getObject("class_id", UUID.class),
        rs.getString("class_name"),
        rs.getString("status"),
        rs.getObject("valid_from", LocalDate.class),
        rs.getObject("valid_until", LocalDate.class));
  }

  private static AcademicTermDto mapTerm(ResultSet rs, List<TermBlackoutDto> blackouts)
      throws SQLException {
    return new AcademicTermDto(
        rs.getObject("id", UUID.class),
        rs.getObject("class_id", UUID.class),
        rs.getString("name"),
        rs.getObject("starts_on", LocalDate.class),
        rs.getObject("ends_on", LocalDate.class),
        rs.getShort("week_start_day"),
        rs.getString("timezone"),
        rs.getBoolean("is_active"),
        blackouts);
  }

  private static TermBlackoutDto mapBlackout(ResultSet rs) throws SQLException {
    return new TermBlackoutDto(
        rs.getObject("id", UUID.class),
        rs.getObject("term_id", UUID.class),
        rs.getObject("from_date", LocalDate.class),
        rs.getObject("to_date", LocalDate.class),
        rs.getString("kind"),
        rs.getString("label"),
        rs.getInt("shift_minutes"),
        rs.getInt("duration_scale_pct"),
        rs.getString("time_shift_json"));
  }

  private static SessionSeriesDto mapSeries(ResultSet rs, List<SessionExceptionDto> exceptions)
      throws SQLException {
    return new SessionSeriesDto(
        rs.getObject("id", UUID.class),
        rs.getObject("course_id", UUID.class),
        rs.getString("course_name"),
        rs.getString("course_code"),
        rs.getString("session_type"),
        rs.getString("title"),
        rs.getString("instructor"),
        rs.getString("location"),
        rs.getString("room"),
        rs.getString("online_url"),
        rs.getShort("day_of_week"),
        formatTime(rs.getTime("start_time")),
        formatTime(rs.getTime("end_time")),
        rs.getString("timezone"),
        rs.getString("week_pattern"),
        rs.getString("custom_weeks"),
        rs.getString("color"),
        rs.getString("status"),
        rs.getInt("version"),
        rs.getObject("linked_resource_id", UUID.class),
        rs.getObject("valid_from", LocalDate.class),
        rs.getObject("valid_until", LocalDate.class),
        rs.getObject("updated_at", OffsetDateTime.class),
        exceptions);
  }

  private static SessionExceptionDto mapException(ResultSet rs) throws SQLException {
    return new SessionExceptionDto(
        rs.getObject("id", UUID.class),
        rs.getObject("series_id", UUID.class),
        rs.getObject("original_date", LocalDate.class),
        rs.getString("action"),
        rs.getObject("new_date", LocalDate.class),
        formatTime(rs.getTime("new_start_time")),
        formatTime(rs.getTime("new_end_time")),
        rs.getString("new_location"),
        rs.getString("new_room"),
        rs.getString("new_online_url"),
        rs.getString("new_instructor"),
        rs.getString("reason"),
        rs.getObject("updated_at", OffsetDateTime.class));
  }

  private static String formatTime(Time time) {
    if (time == null) return null;
    LocalTime value = time.toLocalTime();
    return value.getSecond() == 0 ? value.toString() : value.withSecond(0).toString();
  }
}
