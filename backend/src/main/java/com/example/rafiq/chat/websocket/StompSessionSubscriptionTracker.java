package com.example.rafiq.chat.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class StompSessionSubscriptionTracker {

    private static final String SESSION_SUBSCRIPTIONS_KEY = "rafiq.ws.subscriptions";

    public void init(StompHeaderAccessor accessor) {
        if (accessor.getSessionAttributes() != null) {
            accessor.getSessionAttributes()
                    .putIfAbsent(SESSION_SUBSCRIPTIONS_KEY, new ConcurrentHashMap<String, String>());
        }
    }
    /**
     * Registers a subscription. Returns false if this session is already subscribed to the destination.
     */
    public boolean register(StompHeaderAccessor accessor, String destination, UUID userId) {
        Map<String, String> activeSubs = getSubscriptions(accessor);
        if (activeSubs == null) {
            return true;
        }
        if (activeSubs.containsValue(destination)) {
            log.debug("Ignoring duplicate SUBSCRIBE to '{}' for userId={} (sessionId={})",
                    destination, userId, accessor.getSessionId());
            return false;
        }
        String subId = accessor.getSubscriptionId();
        if (subId != null) {
            activeSubs.put(subId, destination);
        }
        return true;
    }

    public void unregister(StompHeaderAccessor accessor) {
        Map<String, String> activeSubs = getSubscriptions(accessor);
        String subId = accessor.getSubscriptionId();
        if (activeSubs != null && subId != null) {
            activeSubs.remove(subId);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getSubscriptions(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs == null) {
            return null;
        }
        return (Map<String, String>) attrs.get(SESSION_SUBSCRIPTIONS_KEY);
    }
}
