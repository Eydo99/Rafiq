package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.RecoveryCodesAck;
import com.example.rafiq.auth.api.RegenerateRecoveryCodesRequest;
import com.example.rafiq.auth.service.AuthenticatedAccount;
import com.example.rafiq.auth.service.RecoveryCodeManagementService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/totp/recovery-codes")
public class TotpRecoveryCodeController {

  private final RecoveryCodeManagementService managementService;

  public TotpRecoveryCodeController(RecoveryCodeManagementService managementService) {
    this.managementService = managementService;
  }

  @PostMapping("/regenerate")
  public ResponseEntity<RecoveryCodesAck> regenerate(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @Valid @RequestBody RegenerateRecoveryCodesRequest request) {

    List<String> codes =
        managementService.regenerate(account.userId(), request.currentPassword(), request.code());

    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new RecoveryCodesAck(codes));
  }
}
