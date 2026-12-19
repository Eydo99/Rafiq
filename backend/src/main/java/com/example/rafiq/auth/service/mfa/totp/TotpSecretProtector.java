package com.example.rafiq.auth.service.mfa.totp;

public interface TotpSecretProtector {
  byte[] encrypt(String secret);

  String decrypt(byte[] ciphertext);
}
