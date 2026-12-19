package com.example.rafiq.resources.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;

class GoogleDriveUrlsTest {
  private static final String ID = "1AbCdEfGhIjKlMnOp";

  @Test
  void convertsDriveFileLinks() {
    assertThat(
            GoogleDriveUrls.toDownloadUri(
                "https://drive.google.com/file/d/" + ID + "/view?usp=sharing"))
        .contains(URI.create("https://drive.google.com/uc?export=download&id=" + ID));
  }

  @Test
  void convertsOpenAndUcLinks() {
    var expected = URI.create("https://drive.google.com/uc?export=download&id=" + ID);
    assertThat(GoogleDriveUrls.toDownloadUri("https://drive.google.com/open?id=" + ID))
        .contains(expected);
    assertThat(GoogleDriveUrls.toDownloadUri("https://drive.google.com/uc?id=" + ID + "&export=download"))
        .contains(expected);
  }

  @Test
  void exportsGoogleDocsAsPdf() {
    assertThat(GoogleDriveUrls.toDownloadUri("https://docs.google.com/document/d/" + ID + "/edit"))
        .contains(URI.create("https://docs.google.com/document/d/" + ID + "/export?format=pdf"));
    assertThat(
            GoogleDriveUrls.toDownloadUri("https://docs.google.com/presentation/d/" + ID + "/edit"))
        .contains(
            URI.create("https://docs.google.com/presentation/d/" + ID + "/export?format=pdf"));
  }

  @Test
  void rejectsOtherLinks() {
    assertThat(GoogleDriveUrls.toDownloadUri("http://drive.google.com/file/d/" + ID)).isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri("https://evil.example/file/d/" + ID)).isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri("https://drive.google.com.evil.com/file/d/" + ID))
        .isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri("https://user@drive.google.com/file/d/" + ID))
        .isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri("https://drive.google.com/file/d/short")).isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri(null)).isEmpty();
    assertThat(GoogleDriveUrls.toDownloadUri("not a url")).isEmpty();
  }

  @Test
  void onlyAllowsGoogleHostsForRedirects() {
    assertThat(GoogleDriveUrls.isAllowed(URI.create("https://drive.usercontent.google.com/download?id=1"))).isTrue();
    assertThat(GoogleDriveUrls.isAllowed(URI.create("https://doc-0g-ak.googleusercontent.com/x"))).isTrue();
    assertThat(GoogleDriveUrls.isAllowed(URI.create("https://evilgoogleusercontent.com/x"))).isFalse();
    assertThat(GoogleDriveUrls.isAllowed(URI.create("http://drive.google.com/x"))).isFalse();
    assertThat(GoogleDriveUrls.isAllowed(URI.create("https://127.0.0.1/x"))).isFalse();
  }
}
