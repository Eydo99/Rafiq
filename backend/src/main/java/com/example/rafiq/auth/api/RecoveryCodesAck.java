package com.example.rafiq.auth.api;

import java.util.List;

public record RecoveryCodesAck(List<String> recoveryCodes) {
  public RecoveryCodesAck {
    recoveryCodes = List.copyOf(recoveryCodes);
  }
}
