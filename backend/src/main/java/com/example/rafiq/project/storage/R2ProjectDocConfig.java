package com.example.rafiq.project.storage;

import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "rafiq.project.docs.storage", havingValue = "r2")
class R2ProjectDocConfig {

  @Bean
  R2ProjectDocStorage r2ProjectDocStorage(
      @Value("${RAFIQ_R2_ENDPOINT}") URI endpoint,
      @Value("${RAFIQ_R2_BUCKET}") String bucket,
      @Value("${RAFIQ_R2_ACCESS_KEY_ID}") String accessKey,
      @Value("${RAFIQ_R2_SECRET_ACCESS_KEY}") String secretKey) {
    S3Client client =
        S3Client.builder()
            .endpointOverride(endpoint)
            .region(Region.of("auto"))
            .forcePathStyle(true)
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
            .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
            .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
            .overrideConfiguration(
                config ->
                    config
                        .apiCallAttemptTimeout(Duration.ofSeconds(10))
                        .apiCallTimeout(Duration.ofSeconds(25)))
            .build();
    return new R2ProjectDocStorage(client, bucket);
  }
}
