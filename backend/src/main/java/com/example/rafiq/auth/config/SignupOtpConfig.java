package com.example.rafiq.auth.config;

import com.example.rafiq.auth.persistence.repository.AccountProviderIdentityRepository;
import com.example.rafiq.auth.persistence.repository.PendingSignupRepository;
import com.example.rafiq.auth.service.account.SignupAccountWriter;
import com.example.rafiq.auth.service.signup.ConfirmSignupService;
import com.example.rafiq.auth.service.signup.SignupOtpCodeService;
import java.time.Clock;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SignupOtpConfig {

  // @ConditionalOnProperty lets the app start without the OTP key while we’re still wiring signup.
  // If the key is absent,Spring skips creating this bean.
  @Bean
  @ConditionalOnProperty(name = "SIGNUP_OTP_KEY")
  SignupOtpCodeService signupOtpCodeService(@Value("${SIGNUP_OTP_KEY}") String base64Key) {
    byte[] keyBytes;
    try {
      keyBytes = Base64.getDecoder().decode(base64Key);
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException("SIGNUP_OTP_KEY must be valid Base64");
    }
    if (keyBytes.length != 32) {
      throw new IllegalStateException("SIGNUP_OTP_KEY must decode to exactly 32 bytes");
    }
    return new SignupOtpCodeService(keyBytes);
  }

  @Bean
  @ConditionalOnProperty(name = "SIGNUP_OTP_KEY")
  ConfirmSignupService confirmSignupService(
      PendingSignupRepository pendingSignups,
      SignupOtpCodeService otpCodes,
      SignupAccountWriter accountWriter,
      AccountProviderIdentityRepository providerIdentities) {
    return new ConfirmSignupService(
        pendingSignups, otpCodes, accountWriter, providerIdentities, Clock.systemUTC());
  }
}
