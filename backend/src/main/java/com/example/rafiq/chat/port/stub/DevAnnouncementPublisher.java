package com.example.rafiq.chat.port.stub;

import com.example.rafiq.chat.port.AnnouncementPublisher;
import com.example.rafiq.chat.port.portModels.DeadlineAnnouncementRequest;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"dev", "prod"})
public class DevAnnouncementPublisher implements AnnouncementPublisher {

  private static final Logger log = LoggerFactory.getLogger(DevAnnouncementPublisher.class);

  @Override
  public UUID publishDeadlineAnnouncement(DeadlineAnnouncementRequest request) {
    UUID fakeClassItemId = UUID.randomUUID();
    log.info(
        "[DEV STUB] Published deadline announcement '{}' for class {} (deadline={}) ->"
            + " classItemId={}",
        request.title(),
        request.classId(),
        request.deadline(),
        fakeClassItemId);
    return fakeClassItemId;
  }
}
