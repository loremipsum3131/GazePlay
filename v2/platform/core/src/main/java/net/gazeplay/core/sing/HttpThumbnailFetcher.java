package net.gazeplay.core.sing;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Downloads the pictures of "Let's sing" with the JDK's HTTP client (ADR-0017): HTTPS to {@code i.ytimg.com}
 * only, no redirection followed, no cookie, the system's proxy settings not used, a time limit on the connection
 * and another on the whole exchange (body included), a response refused as soon as it exceeds the size limit or
 * when it is not a JPEG picture. The client is created with the first download, never before.
 */
public final class HttpThumbnailFetcher implements SingThumbnails.Fetcher, AutoCloseable {

    /** The only host pictures are downloaded from. */
    static final String HOST = "i.ytimg.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration TOTAL_TIMEOUT = Duration.ofSeconds(10);

    private final String scheme;
    private final String host;
    private final int port;
    private final Duration total;
    private HttpClient client;

    public HttpThumbnailFetcher() {
        this("https", HOST, -1, TOTAL_TIMEOUT);
    }

    /** Another origin and time limit (tests: a server on the loopback interface). */
    HttpThumbnailFetcher(String scheme, String host, int port, Duration total) {
        this.scheme = scheme;
        this.host = host;
        this.port = port;
        this.total = total;
    }

    @Override
    public byte[] fetch(URI uri, int maxBytes) throws IOException {
        if (!scheme.equals(uri.getScheme()) || !host.equals(uri.getHost()) || uri.getPort() != port
            || uri.getRawUserInfo() != null) {
            throw new IOException("Not a YouTube picture address");
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(total).GET().header("Accept", "image/jpeg").build();
        CompletableFuture<HttpResponse<byte[]>> exchange = client().sendAsync(request, info -> body(info, maxBytes));
        try {
            return exchange.get(total.toMillis(), TimeUnit.MILLISECONDS).body();
        } catch (TimeoutException e) {
            throw new IOException("Too slow", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof IOException io ? io : new IOException("Failed", e.getCause());
        } finally {
            // Stops the exchange (connection, body) when it did not complete.
            exchange.cancel(true);
        }
    }

    /** The body of a 200 JPEG response of at most {@code maxBytes}; any other response fails at once. */
    private static HttpResponse.BodySubscriber<byte[]> body(HttpResponse.ResponseInfo info, int maxBytes) {
        if (info.statusCode() != 200) {
            return new LimitedBody(maxBytes, new IOException("HTTP " + info.statusCode()));
        }
        String type = info.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).strip();
        if (!type.startsWith("image/jpeg")) {
            return new LimitedBody(maxBytes, new IOException("Not a JPEG picture"));
        }
        if (info.headers().firstValueAsLong("Content-Length").orElse(-1) > maxBytes) {
            return new LimitedBody(maxBytes, new IOException("Picture too large"));
        }
        return new LimitedBody(maxBytes, null);
    }

    /** Collects at most {@code maxBytes}, cancels the body beyond; or fails at once with {@code failure}. */
    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final int maxBytes;
        private final IOException failure;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private Flow.Subscription subscription;

        LimitedBody(int maxBytes, IOException failure) {
            this.maxBytes = maxBytes;
            this.failure = failure;
        }

        @Override
        public void onSubscribe(Flow.Subscription value) {
            subscription = value;
            if (failure != null) {
                value.cancel();
                result.completeExceptionally(failure);
                return;
            }
            value.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(List<ByteBuffer> items) {
            if (result.isDone()) {
                return;
            }
            for (ByteBuffer item : items) {
                if (bytes.size() + item.remaining() > maxBytes) {
                    subscription.cancel();
                    result.completeExceptionally(new IOException("Picture too large"));
                    return;
                }
                byte[] chunk = new byte[item.remaining()];
                item.get(chunk);
                bytes.write(chunk, 0, chunk.length);
            }
        }

        @Override
        public void onError(Throwable throwable) {
            result.completeExceptionally(throwable);
        }

        @Override
        public void onComplete() {
            result.complete(bytes.toByteArray());
        }

        @Override
        public CompletionStage<byte[]> getBody() {
            return result;
        }
    }

    private synchronized HttpClient client() {
        if (client == null) {
            client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .proxy(HttpClient.Builder.NO_PROXY)
                .build();
        }
        return client;
    }

    /** Stops the exchanges in progress without waiting for them (the application may be closing). */
    @Override
    public synchronized void close() {
        if (client != null) {
            client.shutdownNow();
            client = null;
        }
    }
}
