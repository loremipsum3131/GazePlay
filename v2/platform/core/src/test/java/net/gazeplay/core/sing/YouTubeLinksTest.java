package net.gazeplay.core.sing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Only YouTube links are accepted, and only their identifier is kept (ADR-0017). */
class YouTubeLinksTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "https://youtu.be/NPYr6f9ivXs",
        "https://youtu.be/NPYr6f9ivXs?feature=shared",
        "https://youtu.be/NPYr6f9ivXs?si=AbC123&t=42",
        "  https://youtu.be/NPYr6f9ivXs/ ",
        "youtu.be/NPYr6f9ivXs",
        "http://youtu.be/NPYr6f9ivXs",
        "HTTPS://YOUTU.BE/NPYr6f9ivXs",
        "https://www.youtube.com/watch?v=NPYr6f9ivXs",
        "https://www.youtube.com/watch?feature=shared&v=NPYr6f9ivXs&t=10s",
        "https://youtube.com/watch?v=NPYr6f9ivXs",
        "https://m.youtube.com/watch?v=NPYr6f9ivXs",
        "https://music.youtube.com/watch?v=NPYr6f9ivXs&list=RD",
        "www.youtube.com/watch?v=NPYr6f9ivXs",
        "https://www.youtube.com/shorts/NPYr6f9ivXs",
        "https://youtube.com/shorts/NPYr6f9ivXs?feature=shared",
        "https://www.youtube.com/embed/NPYr6f9ivXs",
        "https://www.youtube-nocookie.com/embed/NPYr6f9ivXs?autoplay=1&rel=0",
        "https://youtube-nocookie.com/embed/NPYr6f9ivXs",
    })
    void knownFormsGiveTheIdentifier(String link) {
        assertThat(YouTubeLinks.videoId(link)).contains("NPYr6f9ivXs");
    }

    @Test
    void theTwoVideosOfTheUsers() {
        assertThat(YouTubeLinks.videoId("https://youtu.be/NPYr6f9ivXs")).contains("NPYr6f9ivXs");
        assertThat(YouTubeLinks.videoId("https://youtu.be/au6du1rItcM")).contains("au6du1rItcM");
        assertThat(YouTubeLinks.videoId("https://youtu.be/a-b_C1234xY")).contains("a-b_C1234xY");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "   ",
        "NPYr6f9ivXs",
        "javascript:alert(1)",
        "javascript://youtu.be/NPYr6f9ivXs",
        "file:///etc/passwd",
        "ftp://youtu.be/NPYr6f9ivXs",
        "https://youtube.com.evil.com/watch?v=NPYr6f9ivXs",
        "https://evil.com/youtu.be/NPYr6f9ivXs",
        "https://youtu.be.evil.com/NPYr6f9ivXs",
        "https://evilyoutube.com/watch?v=NPYr6f9ivXs",
        "https://www.youtube.com@evil.com/watch?v=NPYr6f9ivXs",
        "https://user@youtu.be/NPYr6f9ivXs",
        "https://youtu.be:8080/NPYr6f9ivXs",
        "https://youtu.be/NPYr6f9ivX",
        "https://youtu.be/NPYr6f9ivXs1",
        "https://youtu.be/NPYr6f9ivX%",
        "https://youtu.be/NPYr6f9ivXs/extra",
        "https://youtu.be/",
        "https://www.youtube.com/watch?v=NPYr6f9ivX$",
        "https://www.youtube.com/watch?vv=NPYr6f9ivXs",
        "https://www.youtube.com/watch",
        "https://www.youtube.com/NPYr6f9ivXs",
        "https://www.youtube.com/embed/../../NPYr6f9ivXs",
        "https://www.youtube.com/channel/UCNPYr6f9ivXs",
        "https://www.youtube-nocookie.com/watch?v=NPYr6f9ivXs",
        "https://youtu.be/NPYr6f9ivXs\nhttps://evil.com",
        "https://youtu.be/NPYr 6f9ivXs",
        "https://youtu.be/<script>",
    })
    void otherLinksAreRefused(String link) {
        assertThat(YouTubeLinks.videoId(link)).isEmpty();
    }

    @Test
    void nullAndOverlongLinksAreRefused() {
        assertThat(YouTubeLinks.videoId(null)).isEmpty();
        String longLink = "https://www.youtube.com/watch?v=NPYr6f9ivXs&x=" + "a".repeat(YouTubeLinks.MAX_LINK_LENGTH);
        assertThat(YouTubeLinks.videoId(longLink)).isEmpty();
    }

    @Test
    void addressesAreRebuiltFromTheIdentifierOnly() {
        assertThat(YouTubeLinks.embedUrl("NPYr6f9ivXs"))
            .isEqualTo(URI.create("https://www.youtube-nocookie.com/embed/NPYr6f9ivXs"
                + "?autoplay=1&rel=0&modestbranding=1&playsinline=1"));
        assertThat(YouTubeLinks.thumbnailUrl("au6du1rItcM"))
            .isEqualTo(URI.create("https://i.ytimg.com/vi/au6du1rItcM/hqdefault.jpg"));
        assertThat(YouTubeLinks.shortLink("au6du1rItcM")).isEqualTo("youtu.be/au6du1rItcM");
        assertThatThrownBy(() -> YouTubeLinks.embedUrl("../evil/x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> YouTubeLinks.thumbnailUrl(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theHttpFetcherOnlyAsksYouTubesPictureServer() {
        try (HttpThumbnailFetcher fetcher = new HttpThumbnailFetcher()) {
            // Refused before any connection: no network in tests.
            for (String uri : new String[] {"http://i.ytimg.com/vi/NPYr6f9ivXs/hqdefault.jpg",
                "https://evil.com/vi/NPYr6f9ivXs/hqdefault.jpg", "https://i.ytimg.com:444/vi/x.jpg",
                "https://user@i.ytimg.com/vi/x.jpg", "file:///etc/passwd"}) {
                assertThatThrownBy(() -> fetcher.fetch(URI.create(uri), 1000)).as(uri).isInstanceOf(IOException.class);
            }
        }
    }
}
