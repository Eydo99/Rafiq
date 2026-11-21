package com.example.rafiq.resources.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "resource")
public class ResourceEntity {

    @Id private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(nullable = false, length = 20)
    private String kind;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(name = "resource_url", length = 2000)
    private String resourceUrl;

    protected ResourceEntity() {}

    public ResourceEntity(UUID id, UUID courseId, String kind, String title, String resourceUrl) {
        this.id = id;
        this.courseId = courseId;
        this.kind = kind;
        this.title = title;
        this.resourceUrl = resourceUrl;
    }

    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public String getKind() { return kind; }
    public String getTitle() { return title; }
    public String getResourceUrl() { return resourceUrl; }
}