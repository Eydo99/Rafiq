package com.example.rafiq.auth.api.response;

import java.util.List;

public record RecoveryCodesAck(List<String> recoveryCodes) {
  public RecoveryCodesAck {
    recoveryCodes = List.copyOf(recoveryCodes);
  }
}
