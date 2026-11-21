package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.ConfirmTotpEnrollmentRequest;
import com.example.rafiq.auth.api.ConfirmTotpReplacementRequest;
import com.example.rafiq.auth.api.RecoveryCodesAck;
import com.example.rafiq.auth.api.StartTotpEnrollmentRequest;
import com.example.rafiq.auth.api.StartTotpReplacementRequest;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.EnrollmentSetup;
import com.example.rafiq.auth.service.TotpEnrollmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/totp/enrollment")
public class TotpEnrollmentController {

  private final TotpEnrollmentService enrollmentService;

  public TotpEnrollmentController(TotpEnrollmentService EnrollmentService) {
    this.enrollmentService = EnrollmentService;
  }

  @PostMapping("/start")
  public ResponseEntity<EnrollmentSetup> start(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody StartTotpEnrollmentRequest request) {
    EnrollmentSetup setup =
        enrollmentService.startEnrollment(account.userId(), request.currentPassword());

    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(setup);
  }

  @PostMapping("/confirm")
  public ResponseEntity<RecoveryCodesAck> confirm(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody ConfirmTotpEnrollmentRequest request) {

    List<String> recoveryCodes =
        enrollmentService.confirmEnrollment(account.userId(), request.code());

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RecoveryCodesAck(recoveryCodes));
  }

  @PostMapping("/replacement/start")
  public ResponseEntity<EnrollmentSetup> startReplacement(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody StartTotpReplacementRequest request) {
    EnrollmentSetup setup =
        enrollmentService.startReplacement(
            account.userId(), request.currentPassword(), request.code());

    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(setup);
  }

  @PostMapping("/replacement/confirm")
  public ResponseEntity<RecoveryCodesAck> confirmReplacement(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody ConfirmTotpReplacementRequest request) {
    List<String> recoveryCodes =
        enrollmentService.confirmReplacement(account.userId(), request.code());

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RecoveryCodesAck(recoveryCodes));
  }
}
