package com.example.rafiq.chat.port;

import com.example.rafiq.chat.port.portModels.AnnouncementNotification;

import java.util.List;
import java.util.UUID;

/**
 * Dispatches asynchronous chat notifications (announcements only in V1/V2).
 * Backed by the Notifications service in production.
 */
public interface NotificationPublisher {
    /**
     * Queues a notification for delivery to the specified recipients,
     * respecting quiet hours and user preferences.
     */
    void publishAnnouncementNotification(AnnouncementNotification notification);
}