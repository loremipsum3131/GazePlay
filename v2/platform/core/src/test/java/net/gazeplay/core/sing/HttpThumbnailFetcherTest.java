package net.gazeplay.core.sing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The HTTP client of the pictures against a server of the loopback interface (never the network): the whole
 * exchange is bounded in time and in size.
 */
class HttpThumbnailFetcherTest {

    private static final byte[] JPEG = TestJpegs.of(48, 36);

    private HttpServer server;
    private final CountDownLatch release = new CountDownLatch(1);
    private HttpThumbnailFetcher fetcher;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/ok.jpg", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, JPEG.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(JPEG);
            }
        });
        server.createContext("/slow.jpg", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, 0); // chunked, never ends while the test waits
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(JPEG, 0, 10);
                out.flush();
                release.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                // The client went away: expected.
            }
        });
        server.createContext("/large.jpg", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
            exchange.sendResponseHeaders(200, 0); // no length announced
            try (OutputStream out = exchange.getResponseBody()) {
                for (int i = 0; i < 100; i++) {
                    out.write(new byte[10_000]);
                }
            } catch (IOException e) {
                // The client cancelled: expected.
            }
        });
        server.createContext("/page.html", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, 2);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(new byte[] {'h', 'i'});
            }
        });
        server.createContext("/moved.jpg", exchange -> {
            exchange.getResponseHeaders().set("Location", "http://127.0.0.1/ok.jpg");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        fetcher = new HttpThumbnailFetcher("http", "127.0.0.1", server.getAddress().getPort(), Duration.ofSeconds(2));
    }

    @AfterEach
    void stop() {
        release.countDown();
        fetcher.close();
        server.stop(0);
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }

    @Test
    void aJpegPictureIsReturned() throws IOException {
        assertThat(fetcher.fetch(uri("/ok.jpg"), SingThumbnails.MAX_BYTES)).isEqualTo(JPEG);
    }

    @Test
    void aBodyThatNeverEndsFailsWithinTheTotalTime() {
        long start = System.nanoTime();
        assertThatThrownBy(() -> fetcher.fetch(uri("/slow.jpg"), SingThumbnails.MAX_BYTES))
            .isInstanceOf(IOException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(6));
    }

    @Test
    void aBodyBeyondTheLimitIsRefused() {
        assertThatThrownBy(() -> fetcher.fetch(uri("/large.jpg"), SingThumbnails.MAX_BYTES))
            .isInstanceOf(IOException.class).hasMessageContaining("too large");
    }

    @Test
    void otherTypesAndRedirectionsAreRefused() {
        assertThatThrownBy(() -> fetcher.fetch(uri("/page.html"), SingThumbnails.MAX_BYTES))
            .isInstanceOf(IOException.class);
        assertThatThrownBy(() -> fetcher.fetch(uri("/moved.jpg"), SingThumbnails.MAX_BYTES))
            .isInstanceOf(IOException.class).hasMessageContaining("302");
    }

    @Test
    void closingStopsWithoutWaiting() throws IOException {
        fetcher.fetch(uri("/ok.jpg"), SingThumbnails.MAX_BYTES);
        long start = System.nanoTime();
        fetcher.close();
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
    }
}
