package com.example.rafiq.auth.controller.mfa.management;

import com.example.rafiq.auth.api.request.DisableTotpRequest;
import com.example.rafiq.auth.api.response.TotpStatusAck;
import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.auth.service.mfa.totp.TotpManagementService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth/totp")
public class TotpManagementController {
  private final TotpManagementService managementService;

  public TotpManagementController(TotpManagementService managementService) {
    this.managementService = managementService;
  }

  @GetMapping("/status")
  public ResponseEntity<TotpStatusAck> status(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new TotpStatusAck(managementService.isEnabled(account.userId())));
  }

  @PostMapping("/disable")
  public ResponseEntity<Void> disable(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody DisableTotpRequest request) {

    // MFA can't be disabled for admins
    if (account.roleCodes().contains("ADMIN")) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    managementService.disable(account.userId(), request.currentPassword(), request.code());
    return ResponseEntity.noContent().build();
  }
}
