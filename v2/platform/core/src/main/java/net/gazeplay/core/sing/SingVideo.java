package net.gazeplay.core.sing;

import java.util.Objects;

/**
 * A video of "Let's sing" (ADR-0017): its YouTube identifier and the title shown under its picture.
 *
 * @param id    a YouTube video identifier ({@link YouTubeLinks#isVideoId})
 * @param title shown to the player, one line of at most {@link #MAX_TITLE_LENGTH} characters, never blank
 */
public record SingVideo(String id, String title) {

    /** Longer titles are cut: a tile shows two or three lines. */
    public static final int MAX_TITLE_LENGTH = 80;

    public SingVideo {
        if (!YouTubeLinks.isVideoId(id)) {
            throw new IllegalArgumentException("Not a YouTube video identifier: " + id);
        }
        title = cleanTitle(Objects.requireNonNull(title, "title"));
        if (title.isEmpty()) {
            throw new IllegalArgumentException("Blank title");
        }
    }

    /** {@code title} as kept: control characters and line breaks as spaces, stripped, cut at the maximum length. */
    public static String cleanTitle(String title) {
        StringBuilder clean = new StringBuilder(title.length());
        title.codePoints().forEach(c -> clean.appendCodePoint(Character.isISOControl(c) ? ' ' : c));
        String stripped = clean.toString().strip();
        if (stripped.codePointCount(0, stripped.length()) <= MAX_TITLE_LENGTH) {
            return stripped;
        }
        return stripped.substring(0, stripped.offsetByCodePoints(0, MAX_TITLE_LENGTH)).strip();
    }

    /** The same video with another title. */
    public SingVideo withTitle(String value) {
        return new SingVideo(id, value);
    }
}
