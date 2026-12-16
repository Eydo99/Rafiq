package com.example.rafiq.auth.service.signup;

public final class IssuedCode {

  private final String code;
  private final byte[] verifier;

  IssuedCode(String code, byte[] verifier) {
    this.code = code;
    this.verifier = verifier.clone();
  }

  public String code() {
    return code;
  }

  public byte[] verifier() {
    return verifier.clone();
  }
}
