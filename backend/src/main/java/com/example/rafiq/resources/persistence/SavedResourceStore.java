package com.example.rafiq.resources.persistence;

import com.example.rafiq.resources.api.WorkspaceResourceDtos.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SavedResourceStore {
  private static final String BOOKMARKS = """
      select r.id, r.course_id, r.kind, r.title, r.resource_url, b.folder_id, c.name as course_name
      from resource_bookmark b
      join resource r on r.id = b.resource_id
      join course c on c.id = r.course_id
      join student_course sc on sc.course_id = r.course_id and sc.user_id = b.user_id
      where b.user_id = :student
      """;

  private final JdbcClient jdbc;

  public SavedResourceStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<Folder> folders(UUID student) {
    return jdbc.sql("select id, name from bookmark_folder where user_id = :student order by lower(name), id")
        .param("student", student).query(Folder.class).list();
  }

  public List<Bookmark> bookmarks(UUID student, UUID resourceId) {
    String clause = resourceId == null ? "order by b.created_at desc, r.id" : "and r.id = :id";
    var query = jdbc.sql(BOOKMARKS + clause).param("student", student);
    if (resourceId != null) query.param("id", resourceId);
    return query.query((rs, row) -> {
      Summary resource = WorkspaceResourceQueries.summary(rs);
      return new Bookmark(resource.id(), resource, rs.getObject("course_id", UUID.class),
          rs.getObject("folder_id", UUID.class), resource.resourceUrl());
    }).list();
  }

  public Optional<Folder> createFolder(UUID student, String name) {
    // Lock the account row so concurrent requests cannot create case variants.
    var locked = jdbc.sql("select id from app_user where id = :student for update")
        .param("student", student).query(UUID.class).optional();
    if (locked.isEmpty()) return Optional.empty();
    return jdbc.sql("""
        insert into bookmark_folder (user_id, name)
        select :student, :name
        where not exists (
          select 1 from bookmark_folder where user_id = :student and lower(name) = lower(:name)
        )
        returning id, name
        """).param("student", student).param("name", name).query(Folder.class).optional();
  }

  public boolean move(UUID student, UUID resourceId, UUID folderId) {
    return jdbc.sql("""
        update resource_bookmark b set folder_id = :folderId
        where b.user_id = :student and b.resource_id = :resourceId
          and exists (
            select 1 from resource r join student_course sc on sc.course_id = r.course_id
            where r.id = b.resource_id and sc.user_id = :student
          )
          and (cast(:folderId as uuid) is null or exists (
            select 1 from bookmark_folder f where f.id = :folderId and f.user_id = :student
          ))
        """).param("student", student).param("resourceId", resourceId).param("folderId", folderId)
        .update() == 1;
  }
}
