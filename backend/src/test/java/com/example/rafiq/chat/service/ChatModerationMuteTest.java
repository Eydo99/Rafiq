package com.example.rafiq.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.rafiq.chat.enums.ChatModerationAction;
import com.example.rafiq.chat.enums.ClassRole;
import com.example.rafiq.chat.enums.MuteDuration;
import com.example.rafiq.chat.persistence.ChatModerationLog;
import com.example.rafiq.chat.persistence.ChatMuteEntity;
import com.example.rafiq.chat.port.ClassMembershipChecker;
import com.example.rafiq.chat.repository.ChatMessageRepository;
import com.example.rafiq.chat.repository.ChatModerationLogRepository;
import com.example.rafiq.chat.repository.ChatMuteRepository;
import com.example.rafiq.chat.repository.ChatRoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ChatModerationMuteTest {

  private static final UUID CLASS_ID = UUID.randomUUID();
  private static final UUID LEADER_ID = UUID.randomUUID();
  private static final UUID MOD_ID = UUID.randomUUID();
  private static final UUID OTHER_MOD_ID = UUID.randomUUID();
  private static final UUID MEMBER_ID = UUID.randomUUID();
  private static final UUID OUTSIDER_ID = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

  @Mock private ChatRoomRepository roomRepository;
  @Mock private ChatMessageRepository messageRepository;
  @Mock private ChatModerationLogRepository moderationLogRepository;
  @Mock private ChatMuteRepository muteRepository;
  @Mock private ClassMembershipChecker membershipChecker;
  @Mock private SimpMessagingTemplate messagingTemplate;

  private ChatModerationService service;

  @BeforeEach
  void setUp() {
    Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
    service =
        new ChatModerationService(
            roomRepository,
            messageRepository,
            moderationLogRepository,
            muteRepository,
            membershipChecker,
            messagingTemplate,
            fixedClock);
  }

  @Test
  void muteUser_leaderMutesMemberOneHour_setsExpiresAtAndLogs() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));
    when(membershipChecker.getRole(CLASS_ID, MEMBER_ID)).thenReturn(Optional.of(ClassRole.MEMBER));
    when(muteRepository.findActiveMute(CLASS_ID, MEMBER_ID, NOW)).thenReturn(Optional.empty());
    when(muteRepository.save(any(ChatMuteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    service.muteUser(CLASS_ID, MEMBER_ID, LEADER_ID, MuteDuration.ONE_HOUR, "spam");

    ArgumentCaptor<ChatMuteEntity> muteCaptor = ArgumentCaptor.forClass(ChatMuteEntity.class);
    verify(muteRepository).save(muteCaptor.capture());
    ChatMuteEntity saved = muteCaptor.getValue();
    assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(1, ChronoUnit.HOURS));
    assertThat(saved.getLiftedAt()).isNull();
    assertThat(saved.getMutedBy()).isEqualTo(LEADER_ID);

    ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
    verify(moderationLogRepository).save(logCaptor.capture());
    assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.MUTE_USER);
    assertThat(logCaptor.getValue().getTargetUserId()).isEqualTo(MEMBER_ID);
  }

  @Test
  void muteUser_leaderMutesModeratorOneDay_setsExpiresAtAndLogs() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));
    when(membershipChecker.getRole(CLASS_ID, MOD_ID)).thenReturn(Optional.of(ClassRole.MODERATOR));
    when(muteRepository.findActiveMute(CLASS_ID, MOD_ID, NOW)).thenReturn(Optional.empty());
    when(muteRepository.save(any(ChatMuteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    service.muteUser(CLASS_ID, MOD_ID, LEADER_ID, MuteDuration.ONE_DAY, "cooldown");

    ArgumentCaptor<ChatMuteEntity> muteCaptor = ArgumentCaptor.forClass(ChatMuteEntity.class);
    verify(muteRepository).save(muteCaptor.capture());
    assertThat(muteCaptor.getValue().getExpiresAt()).isEqualTo(NOW.plus(24, ChronoUnit.HOURS));

    ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
    verify(moderationLogRepository).save(logCaptor.capture());
    assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.MUTE_USER);
  }

  @Test
  void muteUser_moderatorMutesMemberIndefinite_setsNullExpiresAtAndLogs() {
    when(membershipChecker.getRole(CLASS_ID, MOD_ID)).thenReturn(Optional.of(ClassRole.MODERATOR));
    when(membershipChecker.getRole(CLASS_ID, MEMBER_ID)).thenReturn(Optional.of(ClassRole.MEMBER));
    when(muteRepository.findActiveMute(CLASS_ID, MEMBER_ID, NOW)).thenReturn(Optional.empty());
    when(muteRepository.save(any(ChatMuteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    service.muteUser(CLASS_ID, MEMBER_ID, MOD_ID, MuteDuration.INDEFINITE, "abuse");

    ArgumentCaptor<ChatMuteEntity> muteCaptor = ArgumentCaptor.forClass(ChatMuteEntity.class);
    verify(muteRepository).save(muteCaptor.capture());
    assertThat(muteCaptor.getValue().getExpiresAt()).isNull();

    ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
    verify(moderationLogRepository).save(logCaptor.capture());
    assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.MUTE_USER);
  }

  @Test
  void muteUser_memberTriesToMute_throwsForbidden() {
    when(membershipChecker.getRole(CLASS_ID, MEMBER_ID)).thenReturn(Optional.of(ClassRole.MEMBER));

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, OUTSIDER_ID, MEMBER_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void muteUser_moderatorTriesToMuteLeader_throwsForbidden() {
    when(membershipChecker.getRole(CLASS_ID, MOD_ID)).thenReturn(Optional.of(ClassRole.MODERATOR));
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, LEADER_ID, MOD_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void muteUser_moderatorTriesToMuteAnotherModerator_throwsForbidden() {
    when(membershipChecker.getRole(CLASS_ID, MOD_ID)).thenReturn(Optional.of(ClassRole.MODERATOR));
    when(membershipChecker.getRole(CLASS_ID, OTHER_MOD_ID))
        .thenReturn(Optional.of(ClassRole.MODERATOR));

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, OTHER_MOD_ID, MOD_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void muteUser_selfMute_throwsForbidden() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, LEADER_ID, LEADER_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void muteUser_targetNotMember_throwsNotFound() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));
    when(membershipChecker.getRole(CLASS_ID, OUTSIDER_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, OUTSIDER_ID, LEADER_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void muteUser_alreadyMuted_throwsConflict() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));
    when(membershipChecker.getRole(CLASS_ID, MEMBER_ID)).thenReturn(Optional.of(ClassRole.MEMBER));
    when(muteRepository.findActiveMute(CLASS_ID, MEMBER_ID, NOW))
        .thenReturn(Optional.of(new ChatMuteEntity()));

    assertThatThrownBy(
            () -> service.muteUser(CLASS_ID, MEMBER_ID, LEADER_ID, MuteDuration.ONE_HOUR, null))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void unmuteUser_byLeaderOrMod_setsLiftedAtAndLogs() {
    ChatMuteEntity activeMute = new ChatMuteEntity();
    activeMute.setClassId(CLASS_ID);
    activeMute.setUserId(MEMBER_ID);
    activeMute.setMutedBy(LEADER_ID);

    when(membershipChecker.getRole(CLASS_ID, MOD_ID)).thenReturn(Optional.of(ClassRole.MODERATOR));
    when(muteRepository.findActiveMute(CLASS_ID, MEMBER_ID, NOW))
        .thenReturn(Optional.of(activeMute));
    when(muteRepository.save(any(ChatMuteEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    service.unmuteUser(CLASS_ID, MEMBER_ID, MOD_ID);

    assertThat(activeMute.getLiftedAt()).isEqualTo(NOW);
    verify(muteRepository).save(eq(activeMute));

    ArgumentCaptor<ChatModerationLog> logCaptor = ArgumentCaptor.forClass(ChatModerationLog.class);
    verify(moderationLogRepository).save(logCaptor.capture());
    assertThat(logCaptor.getValue().getAction()).isEqualTo(ChatModerationAction.UNMUTE_USER);
    assertThat(logCaptor.getValue().getTargetUserId()).isEqualTo(MEMBER_ID);
  }

  @Test
  void unmuteUser_byMember_throwsForbidden() {
    when(membershipChecker.getRole(CLASS_ID, MEMBER_ID)).thenReturn(Optional.of(ClassRole.MEMBER));

    assertThatThrownBy(() -> service.unmuteUser(CLASS_ID, OUTSIDER_ID, MEMBER_ID))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);

    verify(muteRepository, never()).save(any());
  }

  @Test
  void unmuteUser_whenNotMuted_throwsConflict() {
    when(membershipChecker.getRole(CLASS_ID, LEADER_ID)).thenReturn(Optional.of(ClassRole.LEADER));
    when(muteRepository.findActiveMute(CLASS_ID, MEMBER_ID, NOW)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.unmuteUser(CLASS_ID, MEMBER_ID, LEADER_ID))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    verify(muteRepository, never()).save(any());
  }
}
