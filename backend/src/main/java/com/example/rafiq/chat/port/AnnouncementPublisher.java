package com.example.rafiq.chat.port;

import com.example.rafiq.chat.port.portModels.DeadlineAnnouncementRequest;
import java.util.UUID;

/**
 * Publishes deadline announcements through the normal class item publish path so they appear in
 * every member's plan.
 */
public interface AnnouncementPublisher {

  /**
   * Creates a class item from an authorized user's deadline announcement. Implementations that
   * persist a class item must join the caller's transaction so both records commit together.
   *
   * @param request announcement details including the deadline
   * @return the newly created class_item_id to store on the chat message
   */
  UUID publishDeadlineAnnouncement(DeadlineAnnouncementRequest request);
}
