package com.example.rafiq.auth.service.signup;

import java.util.function.Consumer;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

public class SignupOtpEmailSender {

  private final Consumer<SimpleMailMessage> transport;

  // the from address
  private final String from;

  public SignupOtpEmailSender(JavaMailSender mailSender, String from) {
    this(mailSender::send, from);
  }

  public SignupOtpEmailSender(Consumer<SimpleMailMessage> transport, String from) {
    this.transport = transport;
    this.from = from;
  }

  public void send(String recipient, String code) {
    SimpleMailMessage message = new SimpleMailMessage();

    // set the sender
    message.setFrom(from);

    // set the receiver
    message.setTo(recipient);

    // set the subject of mail
    message.setSubject("Your Rafiq verification code");

    // set the message content
    message.setText(
        """
        Your Rafiq verification code is %s.

        It expires 10 minutes after it was issued.
        If you did not request this code, you can ignore this email.
        """
            .formatted(code));

    transport.accept(message);
  }
}
