package com.example.rafiq.resources.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ResourceFileStore {
  public record CachedFile(String sourceUrl, String storedName, long sizeBytes) {}

  private final JdbcClient jdbc;

  public ResourceFileStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** The resource's link, only if the student is enrolled in its course. */
  public Optional<String> sourceUrlForStudent(UUID student, UUID resourceId) {
    return jdbc.sql(
            """
            select r.resource_url
            from resource r
            join student_course sc on sc.course_id = r.course_id and sc.user_id = :student
            where r.id = :resource
            """)
        .param("student", student)
        .param("resource", resourceId)
        .query(String.class)
        .optional();
  }

  public Optional<CachedFile> findCache(UUID resourceId) {
    return jdbc.sql(
            """
            select source_url, stored_name, size_bytes
            from resource_file_cache where resource_id = :resource
            """)
        .param("resource", resourceId)
        .query(
            (rs, row) ->
                new CachedFile(
                    rs.getString("source_url"),
                    rs.getString("stored_name"),
                    rs.getLong("size_bytes")))
        .optional();
  }

  public void saveCache(UUID resourceId, String sourceUrl, String storedName, long sizeBytes) {
    jdbc.sql(
            """
            insert into resource_file_cache (resource_id, source_url, stored_name, size_bytes)
            values (:resource, :source, :name, :size)
            on conflict (resource_id) do update set
              source_url = excluded.source_url,
              stored_name = excluded.stored_name,
              size_bytes = excluded.size_bytes,
              fetched_at = current_timestamp
            """)
        .param("resource", resourceId)
        .param("source", sourceUrl)
        .param("name", storedName)
        .param("size", sizeBytes)
        .update();
  }

  public boolean deleteCache(UUID resourceId) {
    return jdbc.sql("delete from resource_file_cache where resource_id = :resource")
            .param("resource", resourceId)
            .update()
        > 0;
  }
}
