package com.example.rafiq.resources.persistence;

import java.util.UUID;

public interface MaterialRow {
    UUID getId();
    String getKind();
    String getTitle();
    String getCourseName();
    String getResourceUrl();
}