package com.example.rafiq.auth.config;

import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import com.example.rafiq.auth.service.signup.GmailApiSignupMailTransport;
import com.example.rafiq.auth.service.signup.ResendSignupService;
import com.example.rafiq.auth.service.signup.SignupOtpCodeService;
import com.example.rafiq.auth.service.signup.SignupOtpDeliveryService;
import com.example.rafiq.auth.service.signup.SignupOtpEmailSender;
import com.example.rafiq.auth.service.signup.StartSignupService;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rafiq.auth.signup.mail.from")
public class SignupMailConfig {

  @Bean
  @ConditionalOnProperty(
      name = "rafiq.auth.signup.mail.transport",
      havingValue = "smtp",
      matchIfMissing = true)
  SignupOtpEmailSender signupOtpEmailSender(
      JavaMailSender mailSender, @Value("${rafiq.auth.signup.mail.from}") String from) {
    return new SignupOtpEmailSender(mailSender, from);
  }

  @Bean
  @ConditionalOnProperty(name = "rafiq.auth.signup.mail.transport", havingValue = "gmail-api")
  SignupOtpEmailSender gmailSignupOtpEmailSender(
      @Value("${rafiq.auth.signup.mail.from}") String from,
      @Value("${RAFIQ_GMAIL_CLIENT_ID}") String clientId,
      @Value("${RAFIQ_GMAIL_CLIENT_SECRET}") String clientSecret,
      @Value("${RAFIQ_GMAIL_REFRESH_TOKEN}") String refreshToken) {
    var requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(3));
    requestFactory.setReadTimeout(Duration.ofSeconds(5));
    var client = RestClient.builder().requestFactory(requestFactory).build();
    var transport = new GmailApiSignupMailTransport(client, clientId, clientSecret, refreshToken);
    return new SignupOtpEmailSender(transport::send, from);
  }

  @Bean
  @ConditionalOnProperty(name = "SIGNUP_OTP_KEY")
  StartSignupService startSignupService(
      PendingSignupRepository pendingSignups,
      SignupOtpSendRepository sends,
      ApplicationUserRepository users,
      SignupOtpCodeService otpCodes,
      PasswordEncoder passwordEncoder) {
    return new StartSignupService(
        pendingSignups, sends, users, otpCodes, passwordEncoder, Clock.systemUTC());
  }

  @Bean
  @ConditionalOnProperty(name = "SIGNUP_OTP_KEY")
  ResendSignupService resendSignupService(
      PendingSignupRepository pendingSignups,
      SignupOtpSendRepository sends,
      SignupOtpCodeService otpCodes) {
    return new ResendSignupService(pendingSignups, sends, otpCodes, Clock.systemUTC());
  }

  @Bean
  @ConditionalOnProperty(name = "SIGNUP_OTP_KEY")
  SignupOtpDeliveryService signupOtpDeliveryService(
      StartSignupService startSignup,
      ResendSignupService resendSignup,
      SignupOtpEmailSender emailSender) {
    return new SignupOtpDeliveryService(startSignup, resendSignup, emailSender);
  }
}
