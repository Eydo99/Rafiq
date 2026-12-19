package com.example.rafiq.chat.websocket;

import com.example.rafiq.project.event.ProjectEvents;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class StompDestinationParser {

  public static final String USER_ERRORS_DESTINATION = "/user/queue/errors";

  private static final Pattern ROOM_TOPIC_PATTERN =
      Pattern.compile(
          "^/topic/rooms/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$");

  private static final Pattern CLASS_SUMMARY_TOPIC_PATTERN =
      Pattern.compile(
          "^/topic/classes/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/summary$");

  private static final Pattern ROOM_SEND_PATTERN =
      Pattern.compile(
          "^/app/rooms/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/send$");

  public enum SubscribeTargetType {
    USER_ERRORS,
    PROJECT_EVENTS,
    ROOM_TOPIC,
    CLASS_SUMMARY
  }

  public record SubscribeTarget(SubscribeTargetType type, UUID targetId) {}

  public SubscribeTarget parseSubscribeDestination(String destination) {
    if (destination == null) {
      throw new MessageDeliveryException("FORBIDDEN");
    }
    if (USER_ERRORS_DESTINATION.equals(destination)) {
      return new SubscribeTarget(SubscribeTargetType.USER_ERRORS, null);
    }
    if (("/user" + ProjectEvents.QUEUE).equals(destination)) {
      return new SubscribeTarget(SubscribeTargetType.PROJECT_EVENTS, null);
    }

    Matcher roomMatcher = ROOM_TOPIC_PATTERN.matcher(destination);
    if (roomMatcher.matches()) {
      return new SubscribeTarget(
          SubscribeTargetType.ROOM_TOPIC, UUID.fromString(roomMatcher.group(1)));
    }

    Matcher classMatcher = CLASS_SUMMARY_TOPIC_PATTERN.matcher(destination);
    if (classMatcher.matches()) {
      return new SubscribeTarget(
          SubscribeTargetType.CLASS_SUMMARY, UUID.fromString(classMatcher.group(1)));
    }

    log.warn("STOMP SUBSCRIBE rejected: disallowed destination '{}'", destination);
    throw new MessageDeliveryException("FORBIDDEN");
  }

  public UUID parseSendRoomId(String destination) {
    if (destination == null) {
      throw new MessageDeliveryException("FORBIDDEN");
    }
    Matcher matcher = ROOM_SEND_PATTERN.matcher(destination);
    if (!matcher.matches()) {
      log.warn("STOMP SEND rejected: disallowed destination '{}'", destination);
      throw new MessageDeliveryException("FORBIDDEN");
    }
    return UUID.fromString(matcher.group(1));
  }
}
