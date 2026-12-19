package com.example.rafiq.auth.service.signup;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GmailApiSignupMailTransportTest {

  private final RestClient.Builder builder = RestClient.builder();
  private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
  private final GmailApiSignupMailTransport transport =
      new GmailApiSignupMailTransport(builder.build(), "client", "secret", "refresh");
  private final SignupOtpEmailSender sender =
      new SignupOtpEmailSender(transport::send, "Rafiq Verification <sender@example.com>");

  @Test
  void refreshesAuthorizationAndSendsVerificationMessage() {
    server
        .expect(requestTo("https://oauth2.googleapis.com/token"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess("{\"access_token\":\"test-access-token\"}", MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-access-token"))
        .andExpect(jsonPath("$.raw", not(emptyString())))
        .andRespond(withSuccess());

    sender.send("student@example.com", "012345");

    server.verify();
  }

  @Test
  void reportsRejectedAuthorizationAsMailDeliveryFailure() {
    server.expect(requestTo("https://oauth2.googleapis.com/token")).andRespond(withBadRequest());

    assertThrows(MailSendException.class, () -> sender.send("student@example.com", "012345"));

    server.verify();
  }
}
