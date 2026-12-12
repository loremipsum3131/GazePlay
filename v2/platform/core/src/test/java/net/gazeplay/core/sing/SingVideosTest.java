package net.gazeplay.core.sing;

import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.settings.SettingKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The list of videos of a profile ({@code SING_VIDEOS}) and the "Let's sing" switch ({@code SING_ENABLED}). */
class SingVideosTest {

    @TempDir
    Path home;

    @Test
    void aProfileWithoutTheKeysHasItOffWithTheTwoDefaultVideos() {
        SingSettings settings = SingSettings.read(new Properties());
        assertThat(settings.enabled()).isFalse();
        assertThat(settings.videos()).extracting(SingVideo::id).containsExactly("NPYr6f9ivXs", "au6du1rItcM");
        assertThat(settings.videos()).extracting(SingVideo::title).containsExactly("Chanson 1", "Chanson 2");
        assertThat(SingSettings.DEFAULT).isEqualTo(settings);
    }

    @Test
    void onlyTrueTurnsItOn() {
        for (String value : new String[] {"true", " TRUE ", "True"}) {
            Properties p = new Properties();
            p.setProperty(SettingKeys.SING_ENABLED, value);
            assertThat(SingSettings.read(p).enabled()).as(value).isTrue();
        }
        for (String value : new String[] {"false", "yes", "1", ""}) {
            Properties p = new Properties();
            p.setProperty(SettingKeys.SING_ENABLED, value);
            assertThat(SingSettings.read(p).enabled()).as(value).isFalse();
        }
    }

    @Test
    void titlesWithSpecialCharactersAreWrittenAndReadBack() {
        List<SingVideo> videos = List.of(
            new SingVideo("NPYr6f9ivXs", "Frère Jacques; dormez-vous ?"),
            new SingVideo("au6du1rItcM", "A|B \\ C \\; D \\| E"),
            new SingVideo("a-b_C1234xY", "Ünïcödé 漢語 العربية ♪ — \"quotes\" = # ! :"),
            new SingVideo("Zz9_-Zz9_-Z", "trailing backslash \\"));
        String value = SingVideos.format(videos);
        assertThat(SingVideos.parse(value)).isEqualTo(videos);
        assertThat(SingVideos.format(List.of(new SingVideo("NPYr6f9ivXs", "a;b|c\\d"))))
            .isEqualTo("NPYr6f9ivXs|a\\;b\\|c\\\\d");
    }

    @Test
    void anEmptyValueIsAnEmptyListAndBadEntriesAreLeftOut() {
        assertThat(SingVideos.parse("")).isEmpty();
        assertThat(SingVideos.parse("NPYr6f9ivXs|One;bad|Two;;au6du1rItcM;NPYr6f9ivXs|Duplicate;"
            + "a-b_C1234xY|   ;https://youtu.be/au6du1rItcM|Link;au6du1rItcM|Two"))
            .containsExactly(new SingVideo("NPYr6f9ivXs", "One"), new SingVideo("au6du1rItcM", "Two"));
    }

    @Test
    void titlesAreCleanedAndCut() {
        assertThat(new SingVideo("NPYr6f9ivXs", "  line\nbreak\ttab\u0007 ").title()).isEqualTo("line break tab");
        assertThat(new SingVideo("NPYr6f9ivXs", "x".repeat(200)).title()).hasSize(SingVideo.MAX_TITLE_LENGTH);
        assertThatThrownBy(() -> new SingVideo("NPYr6f9ivXs", " \n ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SingVideo("../x", "Title")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void atMostFiftyVideosAreRead() {
        StringBuilder value = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            value.append(String.format(Locale.ROOT, "video%06d|Song %d;", i, i));
        }
        assertThat(SingVideos.parse(value.toString())).hasSize(SingVideos.MAX_VIDEOS);
    }

    @Test
    void addingChecksTheLinkTheListAndTheTitle() {
        SingVideos.Addition added = SingVideos.add(SingVideos.DEFAULT,
            "https://www.youtube.com/watch?v=a-b_C1234xY&feature=shared", "  Une souris verte ", "Chanson 3");
        assertThat(added.added()).isTrue();
        assertThat(added.videos()).last().isEqualTo(new SingVideo("a-b_C1234xY", "Une souris verte"));

        assertThat(SingVideos.add(SingVideos.DEFAULT, "https://youtu.be/a-b_C1234xY", " ", "Chanson 3").videos())
            .last().isEqualTo(new SingVideo("a-b_C1234xY", "Chanson 3"));
        SingVideos.Addition notYouTube = SingVideos.add(SingVideos.DEFAULT, "https://vimeo.com/123", "x", "y");
        assertThat(notYouTube.refusal()).isEqualTo(SingVideos.Refusal.NOT_YOUTUBE);
        assertThat(notYouTube.videos()).isSameAs(SingVideos.DEFAULT);
        assertThat(SingVideos.add(SingVideos.DEFAULT, "youtu.be/au6du1rItcM?feature=shared", "x", "y").refusal())
            .isEqualTo(SingVideos.Refusal.ALREADY_LISTED);
        List<SingVideo> full = SingVideos.parse(java.util.stream.IntStream.range(0, 50)
            .mapToObj(i -> String.format(Locale.ROOT, "video%06d|Song", i)).reduce((a, b) -> a + ";" + b)
            .orElseThrow());
        assertThat(SingVideos.add(full, "https://youtu.be/NPYr6f9ivXs", "x", "y").refusal())
            .isEqualTo(SingVideos.Refusal.FULL);
    }

    @Test
    void videosMoveWithinTheList() {
        SingVideo a = new SingVideo("NPYr6f9ivXs", "A");
        SingVideo b = new SingVideo("au6du1rItcM", "B");
        SingVideo c = new SingVideo("a-b_C1234xY", "C");
        List<SingVideo> list = List.of(a, b, c);
        assertThat(SingVideos.move(list, 2, -1)).containsExactly(a, c, b);
        assertThat(SingVideos.move(list, 0, 1)).containsExactly(b, a, c);
        assertThat(SingVideos.move(list, 0, -1)).isSameAs(list);
        assertThat(SingVideos.move(list, 2, 1)).isSameAs(list);
        assertThat(SingVideos.move(list, 5, -1)).isSameAs(list);
    }

    @Test
    void theProfileFileKeepsBothKeysAndOtherVersionsIgnoreThem() throws IOException {
        ProfileSettings profile = ProfileSettings.load(Profiles.defaultProfile(home), Locale.FRENCH);
        assertThat(profile.settings().sing()).isEqualTo(SingSettings.DEFAULT);
        SingSettings chosen = new SingSettings(true, List.of(new SingVideo("au6du1rItcM", "Pirouette; cacahuète ♪"),
            new SingVideo("NPYr6f9ivXs", "Chanson 1")));
        Map<String, String> keys = chosen.keys();
        profile.apply(keys);
        profile.save(keys);
        assertThat(Files.readString(profile.profile().settingsFile(), java.nio.charset.StandardCharsets.ISO_8859_1))
            .contains("SING_ENABLED=true");
        ProfileSettings again = ProfileSettings.load(Profiles.defaultProfile(home), Locale.FRENCH);
        assertThat(again.settings().sing()).isEqualTo(chosen);
        // The rest of the settings is unchanged.
        assertThat(again.settings().eyeTracker()).isEqualTo("tobii");
    }
}
