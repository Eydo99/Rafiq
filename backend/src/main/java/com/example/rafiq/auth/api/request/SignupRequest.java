package com.example.rafiq.auth.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SignupRequest {

  @NotBlank
  @Email
  @Size(max = 254)
  @Pattern(
      regexp =
          "^[^\\s@]+@(?:gmail\\.com|googlemail\\.com|outlook\\.com|hotmail\\.com|live\\.com|msn\\.com|yahoo\\.com|icloud\\.com|me\\.com|protonmail\\.com|(?:[a-z0-9-]+\\.)+edu\\.eg)$",
      flags = Pattern.Flag.CASE_INSENSITIVE,
      message =
          "Use Gmail, Outlook, Hotmail, Live, MSN, Yahoo, iCloud, Proton, or a university .edu.eg"
              + " address")
  private String email;

  @NotBlank
  @Size(min = 8, max = 128)
  @Pattern(
      regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).+$",
      message =
          "Password must include a lowercase letter, an uppercase letter, a number, and a special"
              + " character")
  private String password;

  @NotBlank
  @Size(min = 3, max = 30)
  @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$")
  private String username;

  public String getUsername() {
    return username;
  }

  public void setUsername(String userName) {
    this.username = userName;
  }

  public SignupRequest() {}

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }
}
