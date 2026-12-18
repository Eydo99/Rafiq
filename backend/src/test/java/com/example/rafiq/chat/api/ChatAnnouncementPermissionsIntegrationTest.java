package com.example.rafiq.chat.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.chat.dto.WsSendMessageRequest;
import com.example.rafiq.chat.enums.ChatMessageKind;
import com.example.rafiq.chat.enums.ChatRoomType;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.persistence.ChatMessageEntity;
import com.example.rafiq.chat.persistence.ChatRoomEntity;
import com.example.rafiq.chat.port.AnnouncementPublisher;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.port.CurrentUserProvider;
import com.example.rafiq.chat.port.portModels.DeadlineAnnouncementRequest;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import com.example.rafiq.chat.websocket.ChatBroadcaster;
import com.example.rafiq.chat.websocket.ChatWebSocketController;
import com.example.rafiq.chat.websocket.StompPrincipal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "MFA_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc(addFilters = false)
@Transactional
class ChatAnnouncementPermissionsIntegrationTest {

  private static final String MESSAGES = "/api/v1/chat/rooms/{roomId}/messages";
  private static final String PIN = "/api/v1/chat/messages/{messageId}/pin";
  private static final String PINNED = "/api/v1/chat/rooms/{roomId}/pinned";

  @Autowired private MockMvc mvc;
  @Autowired private ChatRoomRepository rooms;
  @Autowired private ChatMessageRepository messages;
  @Autowired private ChatWebSocketController webSocket;

  @MockitoBean private CurrentUserProvider currentUser;
  @MockitoBean private ClassMembershipChecker membership;
  @MockitoBean private ChatBroadcaster broadcaster;
  @MockitoBean private AnnouncementPublisher publisher;

  private UUID classId;
  private UUID roomId;
  private UUID leaderId;
  private UUID announcementId;

  @BeforeEach
  void createAnnouncementRoom() {
    classId = UUID.randomUUID();
    roomId = rooms.save(new ChatRoomEntity(classId, null, ChatRoomType.ANNOUNCEMENTS)).getId();
    leaderId = UUID.randomUUID();
    announcementId =
        messages
            .save(
                new ChatMessageEntity(
                    roomId,
                    leaderId,
                    ChatMessageKind.ANNOUNCEMENT,
                    "Exam dates are out",
                    null,
                    null))
            .getId();
  }

  @ParameterizedTest
  @EnumSource(
      value = ClassRole.class,
      names = {"LEADER", "CO_LEADER", "MODERATOR"})
  void announcementManagersCanPostAnAnnouncement(ClassRole role) throws Exception {
    actAs(role);

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"body":"Check the updated timetable"}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.kind").value("ANNOUNCEMENT"))
        .andExpect(jsonPath("$.body").value("Check the updated timetable"));
  }

  @Test
  void regularMemberCannotPostAnAnnouncementThroughHttp() throws Exception {
    actAs(ClassRole.MEMBER);

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"body":"Unauthorized announcement"}
                    """))
        .andExpect(status().isForbidden());
  }

  @Test
  void memberCannotBypassAnnouncementPermissionOverWebSocket() {
    UUID memberId = actAs(ClassRole.MEMBER);
    WsSendMessageRequest request =
        WsSendMessageRequest.builder()
            .clientMessageId("member-announcement")
            .body("Unauthorized announcement")
            .build();

    webSocket.sendMessage(roomId, request, new StompPrincipal(memberId));

    verify(broadcaster)
        .sendErrorToUser(
            eq(memberId), eq("FORBIDDEN"), any(String.class), eq("member-announcement"));
  }

  @Test
  void memberCanReadAndReplyToAnAnnouncement() throws Exception {
    actAs(ClassRole.MEMBER);

    mvc.perform(get(MESSAGES, roomId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.messages[0].id").value(announcementId.toString()));

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"body":"Thanks for the update","replyToId":"%s"}
                    """
                        .formatted(announcementId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.replyToId").value(announcementId.toString()));
  }

  @Test
  void memberCannotUseAnotherRoomsMessageAsAReplyTarget() throws Exception {
    actAs(ClassRole.MEMBER);
    UUID generalRoomId =
        rooms.save(new ChatRoomEntity(classId, null, ChatRoomType.GENERAL)).getId();
    UUID generalMessageId =
        messages
            .save(
                new ChatMessageEntity(
                    generalRoomId,
                    leaderId,
                    ChatMessageKind.TEXT,
                    "General discussion",
                    null,
                    null))
            .getId();

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"body":"Unauthorized announcement","replyToId":"%s"}
                    """
                        .formatted(generalMessageId)))
        .andExpect(status().isNotFound());
  }

  @ParameterizedTest
  @EnumSource(
      value = ClassRole.class,
      names = {"LEADER", "CO_LEADER", "MODERATOR"})
  void announcementManagersCanPinAndUnpinAndMembersCanSeeThePin(ClassRole role) throws Exception {
    UUID actorId = actAs(role);
    mvc.perform(post(PIN, announcementId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pinnedBy").value(actorId.toString()));

    actAs(ClassRole.MEMBER);
    mvc.perform(get(PINNED, roomId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(announcementId.toString()));

    actAs(role);
    mvc.perform(delete(PIN, announcementId)).andExpect(status().isNoContent());
    mvc.perform(get(PINNED, roomId)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
  }

  @Test
  void regularMemberCannotPinOrUnpinThroughTheApi() throws Exception {
    actAs(ClassRole.MEMBER);
    mvc.perform(post(PIN, announcementId)).andExpect(status().isForbidden());

    actAs(ClassRole.LEADER);
    mvc.perform(post(PIN, announcementId)).andExpect(status().isOk());

    actAs(ClassRole.MEMBER);
    mvc.perform(delete(PIN, announcementId)).andExpect(status().isForbidden());
  }

  @Test
  void pinnedListShowsNewestPinFirstEvenWhenAnOlderPinIsRetried() throws Exception {
    UUID newerAnnouncementId =
        messages
            .save(
                new ChatMessageEntity(
                    roomId, leaderId, ChatMessageKind.ANNOUNCEMENT, "New exam room", null, null))
            .getId();

    actAs(ClassRole.LEADER);
    mvc.perform(post(PIN, announcementId)).andExpect(status().isOk());
    mvc.perform(post(PIN, newerAnnouncementId)).andExpect(status().isOk());
    mvc.perform(post(PIN, announcementId)).andExpect(status().isOk());

    actAs(ClassRole.MEMBER);
    mvc.perform(get(PINNED, roomId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].id").value(newerAnnouncementId.toString()))
        .andExpect(jsonPath("$[1].id").value(announcementId.toString()));
  }

  @Test
  void confirmedDeadlineAnnouncementPublishesAndReturnsTheSavedClassItemLink() throws Exception {
    UUID author = actAs(ClassRole.MODERATOR);
    UUID subject = UUID.randomUUID();
    UUID classItem = UUID.randomUUID();
    when(membership.getSubjectIds(classId)).thenReturn(List.of(subject));
    when(publisher.publishDeadlineAnnouncement(
            new DeadlineAnnouncementRequest(
                classId,
                subject,
                author,
                "Exam registration",
                "Register this week",
                Instant.parse("2099-01-20T12:00:00Z"))))
        .thenReturn(classItem);

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(deadlineRequest(subject)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.classItemId").value(classItem.toString()));

    mvc.perform(get(MESSAGES, roomId).param("limit", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.messages[0].body").value("Register this week"))
        .andExpect(jsonPath("$.messages[0].classItemId").value(classItem.toString()));
  }

  @Test
  void regularMemberCannotPublishADeadlineAnnouncement() throws Exception {
    actAs(ClassRole.MEMBER);

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(deadlineRequest(UUID.randomUUID())))
        .andExpect(status().isForbidden());

    verifyNoInteractions(publisher);
  }

  @Test
  void deadlineAnnouncementRejectsSubjectsOutsideTheClassBeforePublishing() throws Exception {
    actAs(ClassRole.LEADER);
    when(membership.getSubjectIds(classId)).thenReturn(List.of(UUID.randomUUID()));

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(deadlineRequest(UUID.randomUUID())))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(publisher);
  }

  @Test
  void deadlineAnnouncementWithoutAClassItemIsNotSavedOrBroadcast() throws Exception {
    actAs(ClassRole.LEADER);
    UUID subject = UUID.randomUUID();
    when(membership.getSubjectIds(classId)).thenReturn(List.of(subject));
    long initialMessageCount = messages.count();

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(deadlineRequest(subject)))
        .andExpect(status().isBadGateway());

    assertEquals(initialMessageCount, messages.count());
    verifyNoInteractions(broadcaster);
  }

  @Test
  void pastDeadlineIsRejectedBeforePublishingOrBroadcasting() throws Exception {
    actAs(ClassRole.LEADER);
    UUID subject = UUID.randomUUID();
    when(membership.getSubjectIds(classId)).thenReturn(List.of(subject));
    long messageCount = messages.count();

    mvc.perform(
            post(MESSAGES, roomId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(deadlineRequest(subject, "2000-01-01T12:00:00Z")))
        .andExpect(status().isBadRequest());

    assertEquals(messageCount, messages.count());
    verifyNoInteractions(publisher, broadcaster);
  }

  private String deadlineRequest(UUID subjectId) {
    return deadlineRequest(subjectId, "2099-01-20T12:00:00Z");
  }

  private String deadlineRequest(UUID subjectId, String deadline) {
    return """
    {"body":"Register this week","announcementTitle":"Exam registration",
     "subjectId":"%s","deadline":"%s"}
    """
        .formatted(subjectId, deadline);
  }

  private UUID actAs(ClassRole role) {
    UUID userId = role == ClassRole.LEADER ? leaderId : UUID.randomUUID();
    when(currentUser.getCurrentUserId()).thenReturn(userId);
    when(membership.isMember(classId, userId)).thenReturn(true);
    when(membership.getRole(classId, userId)).thenReturn(Optional.of(role));
    return userId;
  }
}
