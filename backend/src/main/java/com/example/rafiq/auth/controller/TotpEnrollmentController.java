package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.ConfirmTotpEnrollmentRequest;
import com.example.rafiq.auth.api.StartTotpEnrollmentRequest;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.EnrollmentSetup;
import com.example.rafiq.auth.service.TotpEnrollmentService;
import jakarta.validation.Valid;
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

    return ResponseEntity.ok(setup);
  }

  @PostMapping("/confirm")
  public ResponseEntity<Void> confirm(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody ConfirmTotpEnrollmentRequest request) {
    enrollmentService.confirmEnrollment(account.userId(), request.code());

    return ResponseEntity.noContent().build();
  }
}
