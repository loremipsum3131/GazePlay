package net.gazeplay.core.sing;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

/**
 * Downloads the pictures of "Let's sing" with the JDK's HTTP client (ADR-0017): HTTPS to {@code i.ytimg.com}
 * only, no redirection followed, no cookie, time limits on the connection and the whole request, a response
 * read up to the size limit and refused beyond it, or when it is not a JPEG picture. The client is created with
 * the first download, never before.
 */
public final class HttpThumbnailFetcher implements SingThumbnails.Fetcher, AutoCloseable {

    /** The only host pictures are downloaded from. */
    static final String HOST = "i.ytimg.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private HttpClient client;

    @Override
    public byte[] fetch(URI uri, int maxBytes) throws IOException {
        if (!"https".equals(uri.getScheme()) || !HOST.equals(uri.getHost()) || uri.getPort() != -1
            || uri.getRawUserInfo() != null) {
            throw new IOException("Not a YouTube picture address: " + uri);
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(REQUEST_TIMEOUT).GET()
            .header("Accept", "image/jpeg").build();
        HttpResponse<InputStream> response;
        try {
            response = client().send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode());
            }
            String type = response.headers().firstValue("Content-Type").orElse("")
                .toLowerCase(Locale.ROOT).strip();
            if (!type.startsWith("image/jpeg")) {
                throw new IOException("Not a JPEG picture: " + type);
            }
            long length = response.headers().firstValueAsLong("Content-Length").orElse(-1);
            if (length > maxBytes) {
                throw new IOException("Picture too large: " + length + " bytes");
            }
            byte[] bytes = body.readNBytes(maxBytes + 1);
            if (bytes.length > maxBytes) {
                throw new IOException("Picture too large");
            }
            return bytes;
        }
    }

    private synchronized HttpClient client() {
        if (client == null) {
            client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        }
        return client;
    }

    @Override
    public synchronized void close() {
        if (client != null) {
            client.close();
            client = null;
        }
    }
}
