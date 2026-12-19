package com.example.rafiq.project.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;

final class R2ProjectDocStorage implements AutoCloseable {

  private final S3Client client;
  private final String bucket;

  R2ProjectDocStorage(S3Client client, String bucket) {
    this.client = client;
    this.bucket = bucket;
  }

  void save(String key, MultipartFile file) {
    RequestBody body =
        RequestBody.fromContentProvider(
            () -> {
              try {
                return file.getInputStream();
              } catch (IOException exception) {
                throw new UncheckedIOException(exception);
              }
            },
            file.getSize(),
            "application/octet-stream");
    client.putObject(request -> request.bucket(bucket).key(key), body);
  }

  Resource download(String key) {
    long size;
    try {
      size = client.headObject(request -> request.bucket(bucket).key(key)).contentLength();
    } catch (S3Exception exception) {
      if (exception.statusCode() == 404) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document file not found");
      }
      throw unavailable(exception);
    } catch (SdkException exception) {
      throw unavailable(exception);
    }
    return new AbstractResource() {
      @Override
      public String getDescription() {
        return "R2 project document " + key;
      }

      @Override
      public long contentLength() {
        return size;
      }

      @Override
      public InputStream getInputStream() throws IOException {
        try {
          return client.getObject(request -> request.bucket(bucket).key(key));
        } catch (SdkException exception) {
          throw new IOException("Could not read the stored project document", exception);
        }
      }
    };
  }

  void delete(String key) {
    client.deleteObject(request -> request.bucket(bucket).key(key));
  }

  @Override
  public void close() {
    client.close();
  }

  private ResponseStatusException unavailable(SdkException exception) {
    return new ResponseStatusException(
        HttpStatus.BAD_GATEWAY, "Could not access document storage", exception);
  }
}
