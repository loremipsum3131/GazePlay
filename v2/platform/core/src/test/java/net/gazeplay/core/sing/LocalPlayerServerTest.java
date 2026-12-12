package net.gazeplay.core.sing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The player page of "Let's sing": loopback only, one token, the videos of the list, a fixed page. */
class LocalPlayerServerTest {

    private static final Set<String> LIST = Set.of("NPYr6f9ivXs", "au6du1rItcM");

    private final LocalPlayerServer server = new LocalPlayerServer();

    @AfterEach
    void close() {
        server.close();
    }

    /** A raw HTTP/1.1 request; returns the whole response. */
    private String request(String method, String target, String host) throws IOException {
        try (Socket socket = new Socket(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), server.port())) {
            socket.setSoTimeout(5000);
            OutputStream out = socket.getOutputStream();
            out.write((method + " " + target + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
            out.flush();
            InputStream in = socket.getInputStream();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String host() {
        return "127.0.0.1:" + server.port();
    }

    /** The token of a page address {@code /<token>/<id>}. */
    private static String tokenOf(URI page) {
        String path = page.getPath();
        return path.substring(1, path.lastIndexOf('/'));
    }

    @Test
    void notStartedUntilTheFirstVideoThenLoopbackOnly() throws IOException {
        assertThat(server.port()).isEqualTo(-1);
        URI page = server.pageFor("NPYr6f9ivXs", LIST);
        assertThat(server.address().getAddress().isLoopbackAddress()).isTrue();
        assertThat(server.address().getAddress().getHostAddress()).isEqualTo("127.0.0.1");
        assertThat(page.toString()).matches("http://127\\.0\\.0\\.1:\\d+/[A-Za-z0-9_-]{32}/NPYr6f9ivXs");
        // The same token for the next video of the run.
        URI other = server.pageFor("au6du1rItcM", LIST);
        assertThat(tokenOf(other)).isEqualTo(tokenOf(page));
        assertThatThrownBy(() -> server.pageFor("a-b_C1234xY", LIST)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thePageEmbedsTheNoCookiePlayerWithItsHeaders() throws IOException {
        URI page = server.pageFor("au6du1rItcM", LIST);
        String response = request("GET", page.getRawPath(), host());
        assertThat(response).startsWith("HTTP/1.1 200");
        String lower = response.toLowerCase(java.util.Locale.ROOT);
        assertThat(lower).contains("content-security-policy: default-src 'none'; "
            + "frame-src https://www.youtube-nocookie.com; style-src 'sha256-");
        assertThat(lower).contains("referrer-policy: strict-origin-when-cross-origin")
            .contains("x-content-type-options: nosniff").contains("cache-control: no-store")
            .contains("content-type: text/html; charset=utf-8");
        assertThat(response).contains("<iframe src=\"https://www.youtube-nocookie.com/embed/au6du1rItcM"
            + "?autoplay=1&amp;rel=0&amp;modestbranding=1&amp;playsinline=1\"")
            .contains("referrerpolicy=\"strict-origin-when-cross-origin\"")
            .doesNotContain("<script");
        // The style's hash is the one of the page's style.
        String style = response.substring(response.indexOf("<style>") + 7, response.indexOf("</style>"));
        String hash = java.util.Base64.getEncoder().encodeToString(sha256(style));
        assertThat(LocalPlayerServer.CONTENT_SECURITY_POLICY).contains("'sha256-" + hash + "'");
    }

    private static byte[] sha256(String text) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void everyOtherRequestGets404() throws IOException {
        URI page = server.pageFor("NPYr6f9ivXs", LIST);
        String token = tokenOf(page);
        String wrongToken = (token.charAt(0) == 'A' ? 'B' : 'A') + token.substring(1);
        for (String target : new String[] {"/", "/" + token, "/" + token + "/", "/" + wrongToken + "/NPYr6f9ivXs",
            "/" + token + "/a-b_C1234xY", "/" + token + "/NPYr6f9ivX", "/" + token + "/NPYr6f9ivXs/x",
            "/" + token + "/NPYr6f9ivXs?x=1", "/" + token + "/..%2FNPYr6f9ivXs", "/x/" + token + "/NPYr6f9ivXs"}) {
            String response = request("GET", target, host());
            assertThat(response).as(target).startsWith("HTTP/1.1 404").doesNotContain("<script>");
        }
        for (String method : new String[] {"POST", "HEAD", "PUT", "DELETE", "OPTIONS"}) {
            assertThat(request(method, page.getRawPath(), host())).as(method).startsWith("HTTP/1.1 404");
        }
        assertThat(request("GET", page.getRawPath(), "evil.example:" + server.port())).as("other host")
            .startsWith("HTTP/1.1 404");
        assertThat(request("GET", page.getRawPath(), "localhost:" + server.port())).startsWith("HTTP/1.1 404");
        // A video removed from the list is not served any more.
        server.pageFor("au6du1rItcM", Set.of("au6du1rItcM"));
        assertThat(request("GET", page.getRawPath(), host())).startsWith("HTTP/1.1 404");
    }

    @Test
    void closingStopsTheServer() throws IOException {
        URI page = server.pageFor("NPYr6f9ivXs", LIST);
        server.close();
        assertThat(server.port()).isEqualTo(-1);
        HttpURLConnection connection = (HttpURLConnection) page.toURL().openConnection(java.net.Proxy.NO_PROXY);
        connection.setConnectTimeout(2000);
        assertThatThrownBy(connection::getResponseCode).isInstanceOf(ConnectException.class);
        // Closed for good ("Let's sing" turned off): a page asked afterwards is refused, nothing listens.
        assertThat(server.isClosed()).isTrue();
        assertThatThrownBy(() -> server.pageFor("NPYr6f9ivXs", LIST)).isInstanceOf(IOException.class);
        assertThat(server.port()).isEqualTo(-1);
    }

    @Test
    void slowConnectionsDoNotHoldThePageAndAreBounded() throws Exception {
        assertThat(System.getProperty("sun.net.httpserver.maxReqTime")).isEqualTo(LocalPlayerServer.MAX_SECONDS);
        assertThat(System.getProperty("sun.net.httpserver.maxRspTime")).isEqualTo(LocalPlayerServer.MAX_SECONDS);
        URI page = server.pageFor("NPYr6f9ivXs", LIST);
        java.util.List<Socket> slow = new java.util.ArrayList<>();
        try {
            // Two connections that never finish their request line.
            for (int i = 0; i < 2; i++) {
                slow.add(stalled());
            }
            Thread.sleep(200);
            assertThat(request("GET", page.getRawPath(), host())).startsWith("HTTP/1.1 200");
            // Beyond the threads and the queue, connections are closed at once.
            for (int i = 0; i < LocalPlayerServer.THREADS + LocalPlayerServer.QUEUE + 4; i++) {
                slow.add(stalled());
            }
            long closedByServer = 0;
            for (Socket socket : slow) {
                socket.setSoTimeout(300);
                try {
                    if (socket.getInputStream().read() == -1) {
                        closedByServer++;
                    }
                } catch (java.net.SocketTimeoutException e) {
                    // Still waiting for a thread or reading: kept for now.
                } catch (IOException e) {
                    closedByServer++;
                }
            }
            assertThat(closedByServer).isPositive();
        } finally {
            for (Socket socket : slow) {
                socket.close();
            }
        }
    }

    private Socket stalled() throws IOException {
        Socket socket = new Socket(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), server.port());
        socket.getOutputStream().write("GET /".getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().flush();
        return socket;
    }

    @Test
    void thePageReflectsNothingButAValidIdentifier() {
        assertThatThrownBy(() -> LocalPlayerServer.page("\"><script>")).isInstanceOf(IllegalArgumentException.class);
        assertThat(LocalPlayerServer.page("NPYr6f9ivXs")).contains("<title>GazePlay</title>");
    }
}
