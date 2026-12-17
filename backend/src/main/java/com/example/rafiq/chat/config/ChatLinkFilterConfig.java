package com.example.rafiq.chat.config;

import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatLinkFilterConfig {

  @Bean
  public BlockedLinkDomains blockedLinkDomains() {
    return new BlockedLinkDomains(
        Set.of(
            // Commonly abused URL shorteners & QR redirectors
            "bit.ly",
            "t.ly",
            "tinyurl.com",
            "rebrand.ly",
            "is.gd",
            "v.gd",
            "goo.su",
            "qrco.de",
            "cutt.ly",
            "shorturl.at",
            "rb.gy",
            "ow.ly",
            "tiny.cc",
            // IP loggers / tracking traps
            "grabify.link",
            "iplogger.org",
            "iplogger.com",
            "iplogger.co",
            "2no.co",
            "yip.su"));
  }
}
