package com.example.rafiq.chat.config;

import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatLinkFilterConfig {

    @Bean
    public BlockedLinkDomains blockedLinkDomains() {
        return new BlockedLinkDomains(Set.of("bit.ly", "tinyurl.com", "evil.com", "phishing.test"));
    }
}
