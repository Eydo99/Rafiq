package com.example.rafiq.auth.config;

import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.persistence.repository.SignupOtpSendRepository;
import com.example.rafiq.auth.service.signup.ResendSignupService;
import com.example.rafiq.auth.service.signup.SignupOtpCodeService;
import com.example.rafiq.auth.service.signup.SignupOtpDeliveryService;
import com.example.rafiq.auth.service.signup.SignupOtpEmailSender;
import com.example.rafiq.auth.service.signup.StartSignupService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rafiq.auth.signup.mail.from")
public class SignupMailConfig {

  @Bean
  SignupOtpEmailSender signupOtpEmailSender(
      JavaMailSender mailSender, @Value("${rafiq.auth.signup.mail.from}") String from) {
    return new SignupOtpEmailSender(mailSender, from);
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
