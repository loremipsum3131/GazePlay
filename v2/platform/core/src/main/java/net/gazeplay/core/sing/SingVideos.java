package net.gazeplay.core.sing;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The list of videos of "Let's sing" as written in the profile's {@code GazePlay.properties}
 * ({@code SING_VIDEOS}, ADR-0017): {@code <id>|<title>} entries, in the order of the screen, separated by
 * {@code ;}. In titles, {@code \}, {@code ;} and {@code |} are escaped with a backslash; identifiers never need
 * it. The properties file itself escapes the rest (non-Latin-1 characters, line breaks).
 * <p>
 * Reading is lenient: an entry that cannot be read (identifier not YouTube's, blank title, duplicate) is left
 * out, never the whole list; at most {@link #MAX_VIDEOS} are kept.
 */
public final class SingVideos {

    /** More would not be chosen by gaze on one screen anyway. */
    public static final int MAX_VIDEOS = 50;
    private static final char SEPARATOR = ';';
    private static final char FIELD = '|';
    private static final char ESCAPE = '\\';

    /** The videos of a profile without {@code SING_VIDEOS}: the two songs chosen with the users, to be renamed. */
    public static final List<SingVideo> DEFAULT = List.of(
        new SingVideo("NPYr6f9ivXs", "Chanson 1"),
        new SingVideo("au6du1rItcM", "Chanson 2"));

    private SingVideos() {
    }

    /** The value of {@code SING_VIDEOS} for {@code videos}. */
    public static String format(List<SingVideo> videos) {
        StringBuilder value = new StringBuilder();
        for (SingVideo video : videos) {
            if (!value.isEmpty()) {
                value.append(SEPARATOR);
            }
            value.append(video.id()).append(FIELD);
            for (char c : video.title().toCharArray()) {
                if (c == ESCAPE || c == SEPARATOR || c == FIELD) {
                    value.append(ESCAPE);
                }
                value.append(c);
            }
        }
        return value.toString();
    }

    /**
     * The videos of {@code value}: {@link #DEFAULT} when the key is missing (null), none when it is empty (every
     * video removed by the caregiver).
     */
    public static List<SingVideo> parse(String value) {
        if (value == null) {
            return DEFAULT;
        }
        List<SingVideo> videos = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (String entry : entries(value)) {
            if (videos.size() == MAX_VIDEOS) {
                break;
            }
            SingVideo video = entry(entry);
            if (video != null && ids.add(video.id())) {
                videos.add(video);
            }
        }
        return List.copyOf(videos);
    }

    /** The entries of {@code value}, split at unescaped separators, escapes kept. */
    private static List<String> entries(String value) {
        List<String> entries = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == ESCAPE && i + 1 < value.length()) {
                current.append(c).append(value.charAt(++i));
            } else if (c == SEPARATOR) {
                entries.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        entries.add(current.toString());
        return entries;
    }

    /** One entry, or null when it cannot be read. */
    private static SingVideo entry(String entry) {
        int field = entry.indexOf(FIELD);
        if (field < 0) {
            return null;
        }
        String id = entry.substring(0, field).strip();
        StringBuilder title = new StringBuilder();
        String raw = entry.substring(field + 1);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == ESCAPE && i + 1 < raw.length()) {
                c = raw.charAt(++i);
            }
            title.append(c);
        }
        String clean = SingVideo.cleanTitle(title.toString());
        if (!YouTubeLinks.isVideoId(id) || clean.isEmpty()) {
            return null;
        }
        return new SingVideo(id, clean);
    }

    /** Why a video was not added ({@link #add}). */
    public enum Refusal {
        /** Not one of the YouTube links GazePlay recognises. */
        NOT_YOUTUBE,
        /** The video is already in the list. */
        ALREADY_LISTED,
        /** {@link #MAX_VIDEOS} reached. */
        FULL
    }

    /**
     * The result of {@link #add}: the new list, or why the video was refused.
     *
     * @param videos  the list with the video at its end, or the same list when refused
     * @param refusal null when added
     */
    public record Addition(List<SingVideo> videos, Refusal refusal) {

        public boolean added() {
            return refusal == null;
        }
    }

    /**
     * Adds the video of {@code link} at the end of {@code videos}.
     *
     * @param title        its title; blank: {@code defaultTitle}
     * @param defaultTitle the title of a video added without one ("Song 3")
     */
    public static Addition add(List<SingVideo> videos, String link, String title, String defaultTitle) {
        java.util.Optional<String> id = YouTubeLinks.videoId(link);
        if (id.isEmpty()) {
            return new Addition(videos, Refusal.NOT_YOUTUBE);
        }
        if (videos.stream().anyMatch(video -> video.id().equals(id.get()))) {
            return new Addition(videos, Refusal.ALREADY_LISTED);
        }
        if (videos.size() >= MAX_VIDEOS) {
            return new Addition(videos, Refusal.FULL);
        }
        String clean = SingVideo.cleanTitle(title == null ? "" : title);
        List<SingVideo> added = new ArrayList<>(videos);
        added.add(new SingVideo(id.get(), clean.isEmpty() ? defaultTitle : clean));
        return new Addition(List.copyOf(added), null);
    }

    /** {@code videos} with the video at {@code index} moved by {@code delta} places (unchanged at the ends). */
    public static List<SingVideo> move(List<SingVideo> videos, int index, int delta) {
        int target = index + delta;
        if (index < 0 || index >= videos.size() || target < 0 || target >= videos.size()) {
            return videos;
        }
        List<SingVideo> moved = new ArrayList<>(videos);
        moved.add(target, moved.remove(index));
        return List.copyOf(moved);
    }
}
