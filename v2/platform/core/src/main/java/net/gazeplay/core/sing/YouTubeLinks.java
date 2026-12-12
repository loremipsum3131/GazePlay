package net.gazeplay.core.sing;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * YouTube links of "Let's sing" (ADR-0017): a link typed or pasted by the caregiver is never opened as such. Only
 * the identifier of the video is kept, once the link is recognised as one of the known YouTube forms, and every
 * address GazePlay opens or downloads is rebuilt from it:
 * <ul>
 *   <li>{@code https://youtu.be/<id>}</li>
 *   <li>{@code https://www.youtube.com/watch?v=<id>} (also {@code m.}, {@code music.}, no {@code www.})</li>
 *   <li>{@code https://www.youtube.com/shorts/<id>}, {@code https://www.youtube.com/embed/<id>}</li>
 *   <li>{@code https://www.youtube-nocookie.com/embed/<id>}</li>
 * </ul>
 * Other parameters ({@code ?feature=shared}, {@code &t=42}) are ignored; the scheme may be omitted or be
 * {@code http}. Hosts must match exactly: {@code youtube.com.example.org} is not YouTube.
 */
public final class YouTubeLinks {

    /** An identifier of a YouTube video: 11 characters of the URL-safe base 64 alphabet. */
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    /** Longer links are not pasted by hand: refused before any parsing. */
    static final int MAX_LINK_LENGTH = 2048;
    private static final Set<String> SHORT_HOSTS = Set.of("youtu.be", "www.youtu.be");
    private static final Set<String> MAIN_HOSTS = Set.of("youtube.com", "www.youtube.com", "m.youtube.com",
        "music.youtube.com");
    private static final Set<String> NO_COOKIE_HOSTS = Set.of("youtube-nocookie.com", "www.youtube-nocookie.com");

    private YouTubeLinks() {
    }

    /** Whether {@code id} is a well-formed video identifier. */
    public static boolean isVideoId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    /** The identifier of the video of {@code link}, or empty when it is not a known YouTube link. */
    public static Optional<String> videoId(String link) {
        if (link == null) {
            return Optional.empty();
        }
        String text = link.strip();
        if (text.isEmpty() || text.length() > MAX_LINK_LENGTH || text.chars().anyMatch(c -> c <= ' ' || c == 0x7F)) {
            return Optional.empty();
        }
        if (!text.contains("://")) {
            text = "https://" + text;
        }
        URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))
            || uri.getRawUserInfo() != null || uri.getPort() != -1 || uri.getHost() == null) {
            return Optional.empty();
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        String id;
        if (SHORT_HOSTS.contains(host)) {
            id = single(path, "/");
        } else if (MAIN_HOSTS.contains(host)) {
            if (path.equals("/watch") || path.equals("/watch/")) {
                id = parameter(uri.getRawQuery(), "v");
            } else if (path.startsWith("/shorts/")) {
                id = single(path, "/shorts/");
            } else {
                id = single(path, "/embed/");
            }
        } else if (NO_COOKIE_HOSTS.contains(host)) {
            id = single(path, "/embed/");
        } else {
            id = null;
        }
        return isVideoId(id) ? Optional.of(id) : Optional.empty();
    }

    /**
     * YouTube's player without advertising cookies for the video, started at once, without suggestions of other
     * channels at the end. It plays only inside a page (ADR-0017: {@link LocalPlayerServer}); opened by itself in
     * a browser tab, without a referrer, it shows "Error 153" (measured on 2026-12-12).
     */
    public static URI embedUrl(String id) {
        return URI.create("https://www.youtube-nocookie.com/embed/" + checked(id)
            + "?autoplay=1&rel=0&modestbranding=1&playsinline=1");
    }

    /** The picture of the video (480 x 360 JPEG), the only file downloaded from YouTube. */
    public static URI thumbnailUrl(String id) {
        return URI.create("https://i.ytimg.com/vi/" + checked(id) + "/hqdefault.jpg");
    }

    /** A short link to show the caregiver which video a title stands for. */
    public static String shortLink(String id) {
        return "youtu.be/" + checked(id);
    }

    private static String checked(String id) {
        if (!isVideoId(id)) {
            throw new IllegalArgumentException("Not a YouTube video identifier: " + id);
        }
        return id;
    }

    /** The one segment of {@code path} after {@code prefix}, a trailing slash allowed; null otherwise. */
    private static String single(String path, String prefix) {
        if (!path.startsWith(prefix)) {
            return null;
        }
        String rest = path.substring(prefix.length());
        if (rest.endsWith("/")) {
            rest = rest.substring(0, rest.length() - 1);
        }
        return rest.indexOf('/') >= 0 ? null : rest;
    }

    /** The first value of {@code name} in a raw query, or null. */
    private static String parameter(String query, String name) {
        if (query == null) {
            return null;
        }
        int start = 0;
        while (start <= query.length()) {
            int end = query.indexOf('&', start);
            if (end < 0) {
                end = query.length();
            }
            String pair = query.substring(start, end);
            int equals = pair.indexOf('=');
            if (equals > 0 && pair.substring(0, equals).equals(name)) {
                return pair.substring(equals + 1);
            }
            start = end + 1;
        }
        return null;
    }
}
