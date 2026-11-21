package com.example.rafiq.auth.service;

public interface TotpSecretProtector {
  byte[] encrypt(String secret);

  String decrypt(byte[] ciphertext);
}
