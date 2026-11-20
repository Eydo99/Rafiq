package com.example.rafiq.chat.port.stub;

import com.example.rafiq.chat.port.NotificationPublisher;
import com.example.rafiq.chat.port.portModels.AnnouncementNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevNotificationPublisher implements NotificationPublisher {

  private static final Logger log = LoggerFactory.getLogger(DevNotificationPublisher.class);

  @Override
  public void publishAnnouncementNotification(AnnouncementNotification notification) {
    log.info(
        "[DEV STUB] Queued announcement notification '{}' for {} recipients in class {}",
        notification.title(),
        notification.recipientUserIds().size(),
        notification.classId());
  }
}
