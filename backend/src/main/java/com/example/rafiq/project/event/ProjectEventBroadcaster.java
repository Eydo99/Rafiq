package com.example.rafiq.project.event;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ProjectEventBroadcaster {

  private static final Logger log = LoggerFactory.getLogger(ProjectEventBroadcaster.class);
  private final SimpMessagingTemplate messaging;

  public ProjectEventBroadcaster(SimpMessagingTemplate messaging) {
    this.messaging = messaging;
  }

  @TransactionalEventListener
  public void send(ProjectEvents.Delivery event) {
    for (UUID recipient : event.recipients()) {
      try {
        messaging.convertAndSendToUser(recipient.toString(), ProjectEvents.QUEUE, event.notice());
      } catch (MessagingException exception) {
        log.warn("Could not deliver project update {}", event.notice().type(), exception);
      }
    }
  }
}
