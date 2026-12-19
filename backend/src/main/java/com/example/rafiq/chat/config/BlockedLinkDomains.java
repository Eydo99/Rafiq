package com.example.rafiq.chat.config;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public record BlockedLinkDomains(Set<String> domains) {

    public BlockedLinkDomains {
        domains =
                domains == null
                        ? Set.of()
                        : domains.stream()
                                .map(d -> d.toLowerCase(Locale.ROOT).trim())
                                .map(d -> d.startsWith("www.") ? d.substring(4) : d)
                                .collect(Collectors.toUnmodifiableSet());
    }
}
