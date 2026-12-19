package com.example.rafiq.project.dto;

import com.example.rafiq.project.enums.ProjectDocTag;

public record AttachProjectLinkRequest(String title, String url, ProjectDocTag tag) {}
