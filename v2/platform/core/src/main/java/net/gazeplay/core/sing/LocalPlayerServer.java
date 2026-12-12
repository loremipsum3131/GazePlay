package net.gazeplay.core.sing;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The page that plays a video of "Let's sing" (ADR-0017, decision of the user of 2026-12-12): YouTube's player
 * without advertising cookies ({@code youtube-nocookie.com/embed}) refuses to play when opened by itself in a
 * browser tab ("Error 153": no page around it, no referrer). GazePlay serves that page itself, from the loopback
 * interface only:
 * <ul>
 *   <li>bound to {@code 127.0.0.1}, on a port chosen by the system, started with the first video played (so only
 *       once the profile turned "Let's sing" on), stopped with the application;</li>
 *   <li>one resource, {@code /<token>/<id>}: a random token of 192 bits drawn at start-up, and the identifier of
 *       a video of the profile's list; every other request (other path, token, video, method, host) gets 404;</li>
 *   <li>a fixed page built from the checked identifier only, nothing of the request reflected; a content security
 *       policy allowing the YouTube frame and the page's own style, nothing else; no referrer beyond the origin,
 *       no caching, no type sniffing.</li>
 * </ul>
 */
public final class LocalPlayerServer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LocalPlayerServer.class);
    private static final byte[] LOOPBACK = {127, 0, 0, 1};
    private static final String STYLE = "html,body{margin:0;height:100%;background:#000;overflow:hidden}"
        + "iframe{display:block;border:0;width:100%;height:100%}";
    /** The content security policy of the page: the YouTube frame and the page's own style, nothing else. */
    static final String CONTENT_SECURITY_POLICY = "default-src 'none'; frame-src https://www.youtube-nocookie.com; "
        + "style-src 'sha256-" + sha256(STYLE) + "'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
    /** Threads answering requests: a few slow connections must not hold the page. */
    static final int THREADS = 4;
    /** Connections waiting for a thread; beyond, a connection is closed at once. */
    static final int QUEUE = 8;
    /** Seconds to receive a request, and to send its response, before the connection is closed. */
    static final String MAX_SECONDS = "10";

    static {
        // Read once by the JDK's server when it is first used; set here, before, unless given on the command line.
        // Nothing else in the application uses that server.
        setIfAbsent("sun.net.httpserver.maxReqTime", MAX_SECONDS);
        setIfAbsent("sun.net.httpserver.maxRspTime", MAX_SECONDS);
        setIfAbsent("sun.net.httpserver.maxReqHeaders", "50");
        setIfAbsent("sun.net.httpserver.maxReqHeaderSize", Integer.toString(16 * 1024));
    }

    private static void setIfAbsent(String key, String value) {
        if (System.getProperty(key) == null) {
            System.setProperty(key, value);
        }
    }

    private final SecureRandom random = new SecureRandom();
    private HttpServer server;
    private ExecutorService executor;
    private String token;
    /** The videos of the profile's list: the only pages served. */
    private volatile Set<String> videos = Set.of();
    /** Closed for good: "Let's sing" turned off, or the application closing. */
    private boolean closed;

    /**
     * The address of the page playing {@code id}, the server started if needed. Never on the JavaFX thread.
     *
     * @param listed the identifiers of the profile's list, the only ones served from now on
     * @throws IOException when the loopback port cannot be opened, or the server was closed
     */
    public synchronized URI pageFor(String id, Set<String> listed) throws IOException {
        if (closed) {
            throw new IOException("Player page closed");
        }
        if (!YouTubeLinks.isVideoId(id) || !listed.contains(id)) {
            throw new IllegalArgumentException("Not a video of the list: " + id);
        }
        videos = Set.copyOf(listed);
        if (server == null) {
            start();
        }
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/" + token + "/" + id);
    }

    private void start() throws IOException {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        HttpServer created = HttpServer.create(new InetSocketAddress(InetAddress.getByAddress(LOOPBACK), 0), 0);
        ThreadPoolExecutor pool = new ThreadPoolExecutor(THREADS, THREADS, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(QUEUE), task -> {
                Thread thread = new Thread(task, "gazeplay-sing-player");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());
        pool.allowCoreThreadTimeOut(true);
        executor = pool;
        // A request refused by a full pool: the JDK's server closes its connection.
        created.setExecutor(executor);
        created.createContext("/", this::handle);
        created.start();
        server = created;
        log.info("Let's sing player page served on 127.0.0.1:{}", created.getAddress().getPort());
    }

    /** The port served, or -1 when stopped (tests). */
    synchronized int port() {
        return server == null ? -1 : server.getAddress().getPort();
    }

    /** The address the server is bound to, or null when stopped (tests). */
    synchronized InetSocketAddress address() {
        return server == null ? null : server.getAddress();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String id = videoOf(exchange);
            if (id == null) {
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            byte[] body = page(id).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.getResponseHeaders().set("Content-Security-Policy", CONTENT_SECURITY_POLICY);
            exchange.getResponseHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }

    /** The video of a valid request ({@code GET /<token>/<id>}, host {@code 127.0.0.1:<port>}), else null. */
    private String videoOf(HttpExchange exchange) {
        String expectedToken;
        int port;
        synchronized (this) {
            expectedToken = token;
            port = server == null ? -1 : server.getAddress().getPort();
        }
        if (!"GET".equals(exchange.getRequestMethod()) || expectedToken == null) {
            return null;
        }
        // A page of another site reaching this port through a renamed host (DNS rebinding) is refused.
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (host == null || !host.equals("127.0.0.1:" + port)) {
            return null;
        }
        URI uri = exchange.getRequestURI();
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            return null;
        }
        String path = uri.getRawPath();
        String prefix = "/" + expectedToken + "/";
        if (path == null || !MessageDigest.isEqual(
            path.substring(0, Math.min(path.length(), prefix.length())).getBytes(StandardCharsets.US_ASCII),
            prefix.getBytes(StandardCharsets.US_ASCII))) {
            return null;
        }
        String id = path.substring(prefix.length());
        return YouTubeLinks.isVideoId(id) && videos.contains(id) ? id : null;
    }

    /** The page of {@code id}: YouTube's player without advertising cookies, filling the window. */
    static String page(String id) {
        if (!YouTubeLinks.isVideoId(id)) {
            throw new IllegalArgumentException("Not a YouTube video identifier");
        }
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>GazePlay</title>"
            + "<style>" + STYLE + "</style></head><body>"
            + "<iframe src=\"" + YouTubeLinks.embedUrl(id).toString().replace("&", "&amp;")
            + "\" title=\"YouTube\""
            + " allow=\"autoplay; fullscreen; encrypted-media\" allowfullscreen"
            + " referrerpolicy=\"strict-origin-when-cross-origin\"></iframe></body></html>";
    }

    private static String sha256(String text) {
        try {
            return Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether {@link #close()} was called: no page is served any more. */
    public synchronized boolean isClosed() {
        return closed;
    }

    /** Stops the server at once, for good, and releases its threads; {@link #pageFor} then fails. */
    @Override
    public synchronized void close() {
        closed = true;
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        token = null;
    }
}
