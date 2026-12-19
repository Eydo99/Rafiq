package com.example.rafiq.chat.service;

import com.example.rafiq.chat.config.BlockedLinkDomains;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatLinkFilterService {

    private static final Pattern URL_PATTERN =
            Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+");

    private final BlockedLinkDomains blockedLinkDomains;

    public ChatLinkFilterService(BlockedLinkDomains blockedLinkDomains) {
        this.blockedLinkDomains = blockedLinkDomains;
    }

    public void validateMessageContent(String content) {
        if (content == null || content.isBlank()) {
            return;
        }
        Matcher matcher = URL_PATTERN.matcher(content);
        while (matcher.find()) {
            String rawUrl = stripTrailingPunctuation(matcher.group());
            String normalized =
                    rawUrl.toLowerCase(Locale.ROOT).startsWith("www.")
                            ? "http://" + rawUrl
                            : rawUrl;
            String host = extractHost(normalized);
            if (host != null && isBlocked(host)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Message contains a blocked link");
            }
        }
    }

    private boolean isBlocked(String host) {
        for (String blocked : blockedLinkDomains.domains()) {
            if (host.equals(blocked) || host.endsWith("." + blocked)) {
                return true;
            }
        }
        return false;
    }

    private static String stripTrailingPunctuation(String url) {
        int end = url.length();
        while (end > 0) {
            char c = url.charAt(end - 1);
            if (c == '.' || c == ',' || c == ')' || c == '!' || c == '?' || c == ';') {
                end--;
            } else {
                break;
            }
        }
        return url.substring(0, end);
    }

    private static String extractHost(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) {
                return null;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            return lower.startsWith("www.") ? lower.substring(4) : lower;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
