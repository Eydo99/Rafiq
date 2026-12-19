package com.example.rafiq.auth.service.signup;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public final class GmailApiSignupMailTransport {

  private static final Logger log = LoggerFactory.getLogger(GmailApiSignupMailTransport.class);

  private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
  private static final String SEND_URL =
      "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

  private final RestClient client;
  private final String clientId;
  private final String clientSecret;
  private final String refreshToken;

  public GmailApiSignupMailTransport(
      RestClient client, String clientId, String clientSecret, String refreshToken) {
    this.client = client;
    this.clientId = clientId;
    this.clientSecret = clientSecret;
    this.refreshToken = refreshToken;
  }

  public void send(SimpleMailMessage message) {
    String raw;
    try {
      raw = encodeMessage(message);
    } catch (MessagingException | IOException exception) {
      log.warn(
          "Gmail signup email could not be encoded ({})", exception.getClass().getSimpleName());
      throw new MailSendException("Could not encode signup email for Gmail");
    }

    String token = accessToken();
    try {
      client
          .post()
          .uri(SEND_URL)
          .headers(headers -> headers.setBearerAuth(token))
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("raw", raw))
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientException exception) {
      logFailure("message send", exception);
      throw new MailSendException("Could not send signup email through the Gmail API");
    }
  }

  private String accessToken() {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("grant_type", "refresh_token");
    form.add("client_id", clientId);
    form.add("client_secret", clientSecret);
    form.add("refresh_token", refreshToken);

    try {
      var response =
          client
              .post()
              .uri(TOKEN_URL)
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(new ParameterizedTypeReference<Map<String, Object>>() {});
      if (response != null
          && response.get("access_token") instanceof String token
          && !token.isBlank()) {
        return token;
      }
    } catch (RestClientException exception) {
      logFailure("token refresh", exception);
      throw new MailSendException("Could not refresh Gmail signup email authorization");
    }
    log.warn("Gmail signup email token refresh returned no access token");
    throw new MailSendException("Google did not return an access token for signup email");
  }

  private static void logFailure(String stage, RestClientException exception) {
    if (exception instanceof RestClientResponseException response) {
      log.warn("Gmail signup email {} failed (HTTP {})", stage, response.getStatusCode().value());
      return;
    }
    log.warn("Gmail signup email {} failed ({})", stage, exception.getClass().getSimpleName());
  }

  private static String encodeMessage(SimpleMailMessage message)
      throws MessagingException, IOException {
    var mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
    var helper = new MimeMessageHelper(mimeMessage, StandardCharsets.UTF_8.name());
    helper.setValidateAddresses(true);
    helper.setFrom(message.getFrom());
    helper.setTo(message.getTo());
    helper.setSubject(message.getSubject());
    helper.setText(message.getText());
    mimeMessage.saveChanges();

    var bytes = new ByteArrayOutputStream();
    mimeMessage.writeTo(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
  }
}
