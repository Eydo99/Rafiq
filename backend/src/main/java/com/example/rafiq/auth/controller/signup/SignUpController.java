package com.example.rafiq.auth.controller.signup;

import com.example.rafiq.auth.api.request.SignupRequest;
import com.example.rafiq.auth.api.request.SignupResendRequest;
import com.example.rafiq.auth.api.request.SignupVerifyRequest;
import com.example.rafiq.auth.api.response.SignupAck;
import com.example.rafiq.auth.service.google.GoogleSignupClaim;
import com.example.rafiq.auth.service.signup.ConfirmSignupService;
import com.example.rafiq.auth.service.signup.SignupOtpDeliveryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth/signup")
public class SignUpController {

  private static final SignupAck ACK =
      new SignupAck("If an account can be created with this email, we’ll send you instructions.");

  private final Optional<SignupOtpDeliveryService> otpDelivery;
  private final Optional<ConfirmSignupService> confirmation;

  public SignUpController(
      Optional<SignupOtpDeliveryService> otpDelivery, Optional<ConfirmSignupService> confirmation) {
    this.otpDelivery = otpDelivery;
    this.confirmation = confirmation;
  }

  @PostMapping
  public ResponseEntity<SignupAck> signup(
      @Valid @RequestBody SignupRequest request, HttpServletRequest httpRequest) {
    otpDelivery
        .orElseThrow(SignUpController::signupUnavailable)
        .startAndSend(
            request.getEmail(),
            request.getUsername(),
            request.getPassword(),
            GoogleSignupClaim.read(httpRequest, Instant.now()));
    return ResponseEntity.ok(ACK);
  }

  @PostMapping("/resend")
  public ResponseEntity<SignupAck> resend(@Valid @RequestBody SignupResendRequest request) {
    otpDelivery.orElseThrow(SignUpController::signupUnavailable).resendAndSend(request.email());
    return ResponseEntity.ok(ACK);
  }

  @PostMapping("/verify")
  public ResponseEntity<SignupAck> verify(@Valid @RequestBody SignupVerifyRequest request) {
    boolean verified =
        confirmation
            .orElseThrow(SignUpController::signupUnavailable)
            .confirm(request.email(), request.code());

    if (verified) {
      return ResponseEntity.noContent().build();
    }
    return ResponseEntity.badRequest()
        .body(new SignupAck("The verification code is invalid or expired."));
  }

  private static ResponseStatusException signupUnavailable() {
    return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Signup is unavailable");
  }
}
