package com.example.rafiq.resources.service;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Downloads a PDF from an allowed Google host, following only allowed redirects. */
@Component
public class PdfFetcher {
  private static final int MAX_REDIRECTS = 5;
  private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

  public static class PdfFetchException extends IOException {
    public PdfFetchException(String message) {
      super(message);
    }
  }

  private final HttpClient client =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(10))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();
  private final long maxBytes;

  public PdfFetcher(
      @Value("${rafiq.resources.file-cache.max-bytes:52428800}") long maxBytes) {
    this.maxBytes = maxBytes;
  }

  /** Writes the PDF to {@code target} and returns its size in bytes. */
  public long fetchTo(URI start, Path target) throws IOException, InterruptedException {
    URI current = start;
    for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
      if (!GoogleDriveUrls.isAllowed(current)) {
        throw new PdfFetchException("Redirected to a host that is not allowed");
      }
      HttpRequest request =
          HttpRequest.newBuilder(current)
              .timeout(Duration.ofSeconds(60))
              .header("Accept", "application/pdf,*/*")
              .GET()
              .build();
      HttpResponse<InputStream> response =
          client.send(request, HttpResponse.BodyHandlers.ofInputStream());
      int status = response.statusCode();
      try (InputStream body = response.body()) {
        if (status >= 300 && status < 400) {
          String location =
              response
                  .headers()
                  .firstValue("Location")
                  .orElseThrow(() -> new PdfFetchException("Redirect without a location"));
          current = current.resolve(location);
          continue;
        }
        if (status != 200) {
          throw new PdfFetchException("The source returned HTTP " + status);
        }
        return copyPdf(body, target);
      }
    }
    throw new PdfFetchException("Too many redirects");
  }

  private long copyPdf(InputStream raw, Path target) throws IOException {
    try (InputStream in = new BufferedInputStream(raw);
        OutputStream out =
            Files.newOutputStream(
                target,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE)) {
      byte[] head = in.readNBytes(PDF_MAGIC.length);
      if (!Arrays.equals(head, PDF_MAGIC)) {
        throw new PdfFetchException(
            "The link did not return a PDF. Check that it is shared with “Anyone with the link”.");
      }
      out.write(head);
      long total = head.length;
      byte[] buffer = new byte[8192];
      int read;
      while ((read = in.read(buffer)) != -1) {
        total += read;
        if (total > maxBytes) throw new PdfFetchException("The PDF is too large");
        out.write(buffer, 0, read);
      }
      return total;
    }
  }
}
