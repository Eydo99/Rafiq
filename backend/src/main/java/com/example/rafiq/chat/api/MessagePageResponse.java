package com.example.rafiq.chat.api;

import java.util.List;

public record MessagePageResponse(
        List<ChatMessageResponse> messages,
        String nextCursor,
        boolean hasMore) {}
