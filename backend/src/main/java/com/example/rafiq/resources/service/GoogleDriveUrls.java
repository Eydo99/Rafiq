package com.example.rafiq.resources.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns Google Drive / Docs share links into direct PDF download links, and vets hosts. */
public final class GoogleDriveUrls {
  private static final Pattern FILE_PATH = Pattern.compile("^/file/d/([A-Za-z0-9_-]{10,})");
  private static final Pattern DOC_PATH =
      Pattern.compile("^/(document|presentation|spreadsheets)/d/([A-Za-z0-9_-]{10,})");
  private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_-]{10,}$");
  private static final Set<String> ALLOWED_HOSTS =
      Set.of("drive.google.com", "docs.google.com", "drive.usercontent.google.com");

  private GoogleDriveUrls() {}

  /** Direct-download URI for a Google link, or empty when the link is not a supported one. */
  public static Optional<URI> toDownloadUri(String link) {
    URI uri = parseHttps(link);
    if (uri == null) return Optional.empty();
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    String path = uri.getRawPath() == null ? "" : uri.getRawPath();

    if (host.equals("drive.google.com")) {
      Matcher file = FILE_PATH.matcher(path);
      String id = file.find() ? file.group(1) : queryParam(uri.getRawQuery(), "id");
      if (id != null && ID.matcher(id).matches()) {
        return Optional.of(URI.create("https://drive.google.com/uc?export=download&id=" + id));
      }
    } else if (host.equals("docs.google.com")) {
      Matcher doc = DOC_PATH.matcher(path);
      if (doc.find()) {
        return Optional.of(
            URI.create(
                "https://docs.google.com/" + doc.group(1) + "/d/" + doc.group(2)
                    + "/export?format=pdf"));
      }
    }
    return Optional.empty();
  }

  /** True only for hosts we are willing to download from (including redirect targets). */
  public static boolean isAllowedHost(String host) {
    if (host == null) return false;
    String h = host.toLowerCase(Locale.ROOT);
    return ALLOWED_HOSTS.contains(h) || h.endsWith(".googleusercontent.com");
  }

  /** True when the URI is https on the default port, without credentials, on an allowed host. */
  public static boolean isAllowed(URI uri) {
    return "https".equalsIgnoreCase(uri.getScheme())
        && uri.getUserInfo() == null
        && (uri.getPort() == -1 || uri.getPort() == 443)
        && isAllowedHost(uri.getHost());
  }

  private static URI parseHttps(String link) {
    if (link == null || link.isBlank()) return null;
    try {
      URI uri = new URI(link.strip());
      return "https".equalsIgnoreCase(uri.getScheme())
              && uri.getHost() != null
              && uri.getUserInfo() == null
              && (uri.getPort() == -1 || uri.getPort() == 443)
          ? uri
          : null;
    } catch (URISyntaxException e) {
      return null;
    }
  }

  private static String queryParam(String rawQuery, String name) {
    if (rawQuery == null) return null;
    for (String pair : rawQuery.split("&")) {
      int eq = pair.indexOf('=');
      if (eq > 0 && pair.substring(0, eq).equals(name)) return pair.substring(eq + 1);
    }
    return null;
  }
}
