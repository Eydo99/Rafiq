package com.example.rafiq.chat.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rafiq.chat.config.BlockedLinkDomains;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ChatLinkFilterServiceTest {

    private ChatLinkFilterService service;

    @BeforeEach
    void setUp() {
        BlockedLinkDomains domains =
                new BlockedLinkDomains(Set.of("bit.ly", "tinyurl.com", "evil.com", "phishing.test"));
        service = new ChatLinkFilterService(domains);
    }

    @Test
    void plainTextWithoutLinksPasses() {
        assertThatCode(() -> service.validateMessageContent("Hello class, exam is tomorrow!"))
                .doesNotThrowAnyException();
    }

    @Test
    void allowedLinksPass() {
        assertThatCode(() -> service.validateMessageContent("Check https://github.com/rafiq for code"))
                .doesNotThrowAnyException();
    }

    @Test
    void exactBlockedDomainThrowsBadRequest() {
        assertThatThrownBy(() -> service.validateMessageContent("Visit https://evil.com/path"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void wwwAndUppercaseVariantsThrowBadRequest() {
        assertThatThrownBy(() -> service.validateMessageContent("Click www.EVIL.com/test!"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void subdomainOfBlockedDomainThrowsBadRequest() {
        assertThatThrownBy(() -> service.validateMessageContent("Login at https://phishing.evil.com/login"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void nonSubdomainSuffixMatchPasses() {
        assertThatCode(() -> service.validateMessageContent("Safe site https://not-evil.com"))
                .doesNotThrowAnyException();
    }
}
