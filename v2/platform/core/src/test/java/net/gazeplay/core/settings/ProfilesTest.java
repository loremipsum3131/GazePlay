package net.gazeplay.core.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProfilesTest {

    @TempDir
    Path home;

    private Path profiles() throws IOException {
        return Files.createDirectories(Profiles.profilesFolder(home));
    }

    @Test
    void theDefaultProfileIsTheV1File() {
        Profile profile = Profiles.defaultProfile(home);

        assertThat(profile.isDefault()).isTrue();
        assertThat(profile.settingsFile()).isEqualTo(home.resolve("GazePlay").resolve("GazePlay.properties"));
    }

    @Test
    void aNamedProfileIsAFolderOfProfiles() {
        Profile profile = Profiles.named(home, "Léo").orElseThrow();

        assertThat(profile.isDefault()).isFalse();
        assertThat(profile.settingsFile())
            .isEqualTo(home.resolve("GazePlay").resolve("profiles").resolve("Léo").resolve("GazePlay.properties"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Léo", "Marie-Anne", "Tom (2)", "d'Artagnan", "_test", "élève 3", "J.B", "漢字", "Con (2)"})
    void simpleNamesAreValid(String name) {
        assertThat(Profiles.isValidName(name)).isTrue();
        assertThat(Profiles.named(home, name)).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "..", "../x", "a/b", "a\\b", ".hidden", "-x", "a..b", "Léo.", "Léo ", "CON",
        "nul", "com1.txt", "LPT9", "COM¹", "LPT².txt", "¹x", "a⅓", "a:b", "a\nb", "a*b", "a\"b", "abcdefghijabcdefghijabcdefghijabcdefghijabcdefghijabcdefghijabcde"})
    void otherNamesAreRefused(String name) {
        assertThat(Profiles.isValidName(name)).isFalse();
        assertThat(Profiles.named(home, name)).isEmpty();
    }

    @Test
    void nullIsNotAName() {
        assertThat(Profiles.isValidName(null)).isFalse();
    }

    @Test
    void noProfilesFolderMeansNoProfile() {
        assertThat(Profiles.list(home)).isEmpty();
    }

    @Test
    void theProfilesAreTheVisibleFoldersSortedByName() throws IOException {
        Path profiles = profiles();
        Files.createDirectories(profiles.resolve("Zoé"));
        Files.createDirectories(profiles.resolve("Arthur"));
        Files.createDirectories(profiles.resolve(".cache"));
        Files.createDirectories(profiles.resolve("bad*name"));
        Files.writeString(profiles.resolve("notes.txt"), "not a profile");

        assertThat(Profiles.list(home)).extracting(Profile::name).containsExactly("Arthur", "Zoé");
    }

    /** As in v1: a profile folder linked to another disk is listed, read and written. */
    @Test
    void aLinkedProfileIsListedReadAndWritten() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("other-disk/Linked"));
        Files.writeString(elsewhere.resolve(Profiles.SETTINGS_FILE), "EYE_TRACKER=tobii\nFIXATION_LENGTH=900\n");
        Files.createDirectories(profiles().resolve("Arthur"));
        if (!link(profiles().resolve("Linked"), elsewhere)) {
            return;
        }

        assertThat(Profiles.list(home)).extracting(Profile::name).containsExactly("Arthur", "Linked");
        Profile linked = Profiles.named(home, "Linked").orElseThrow();
        assertThat(linked.directory()).isEqualTo(profiles().resolve("Linked"));
        ProfileSettings settings = ProfileSettings.load(linked, Locale.ENGLISH);
        assertThat(settings.settings().eyeTracker()).isEqualTo("tobii");

        assertThat(settings.save(Map.of("FIXATION_LENGTH", "1200"))).isTrue();
        assertThat(Files.readString(elsewhere.resolve(Profiles.SETTINGS_FILE))).contains("FIXATION_LENGTH=1200")
            .contains("EYE_TRACKER=tobii");
        assertThat(elsewhere.resolve(Profiles.SETTINGS_FILE + ".bak")).exists();
    }

    /** As in v1: {@code ~/GazePlay/profiles} itself linked to another disk. */
    @Test
    void aLinkedProfilesFolderIsFollowed() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("other-disk/profiles"));
        Files.createDirectories(elsewhere.resolve("Léo"));
        Files.writeString(elsewhere.resolve("Léo").resolve(Profiles.SETTINGS_FILE), "EYE_TRACKER=tobii\n");
        Files.createDirectories(Profiles.gazePlayFolder(home));
        if (!link(Profiles.profilesFolder(home), elsewhere)) {
            return;
        }

        assertThat(Profiles.list(home)).extracting(Profile::name).containsExactly("Léo");
        Profile leo = Profiles.named(home, "Léo").orElseThrow();
        assertThat(ProfileSettings.load(leo, Locale.ENGLISH).settings().eyeTracker()).isEqualTo("tobii");

        // A new profile (--user) is created through the link, where v1 would create it.
        Profile newcomer = Profiles.named(home, "Newcomer").orElseThrow();
        assertThat(ProfileSettings.load(newcomer, Locale.ENGLISH).save(Map.of("EYE_TRACKER", "tobii"))).isTrue();
        assertThat(elsewhere.resolve("Newcomer").resolve(Profiles.SETTINGS_FILE)).isRegularFile();
    }

    @Test
    void aLinkToNoFolderIsNotListed() throws IOException {
        Path file = Files.writeString(home.resolve("file.txt"), "not a folder");
        if (!link(profiles().resolve("Dangling"), home.resolve("missing"))
            || !link(profiles().resolve("ToFile"), file)) {
            return;
        }

        assertThat(Profiles.list(home)).isEmpty();
    }

    @Test
    void aLinkWithAnInvalidNameIsNotListed() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("elsewhere"));
        if (!link(profiles().resolve("bad*name"), elsewhere)) {
            return;
        }

        assertThat(Profiles.list(home)).isEmpty();
    }

    @Test
    void thePictureOfALinkedProfileIsRead() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("other-disk/Linked"));
        Path picture = Files.write(elsewhere.resolve("photo.png"), new byte[] {1});
        if (!link(profiles().resolve("Linked"), elsewhere)) {
            return;
        }
        Profile linked = Profiles.named(home, "Linked").orElseThrow();

        assertThat(Profiles.picture(linked, profiles().resolve("Linked/photo.png").toString())).isPresent();
        assertThat(Profiles.picture(linked, picture.toString())).isPresent();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "''|EMPTY", "' '|FIRST_CHARACTER", ".hidden|FIRST_CHARACTER", "-x|FIRST_CHARACTER", "a/b|CHARACTERS",
        "a\\b|CHARACTERS", "a*b|CHARACTERS", "a..b|DOUBLE_DOT", "Léo.|TRAILING", "'Léo '|TRAILING", "CON|WINDOWS_DEVICE",
        "com1.txt|WINDOWS_DEVICE", "COM¹|CHARACTERS",
        "abcdefghijabcdefghijabcdefghijabcdefghijabcdefghijabcdefghijabcde|TOO_LONG"})
    void theReasonOfARefusalIsExact(String name, Profiles.NameProblem problem) {
        assertThat(Profiles.nameProblem(name)).contains(problem);
        assertThat(problem.messageKey()).startsWith("profiles.invalid.");
    }

    @Test
    void aValidNameHasNoProblem() {
        assertThat(Profiles.nameProblem("Léo")).isEmpty();
        assertThat(Profiles.nameProblem(null)).contains(Profiles.NameProblem.EMPTY);
    }

    /** Creates a symbolic link; false when this system cannot (Windows without the privilege). */
    private static boolean link(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
            return true;
        } catch (UnsupportedOperationException | IOException e) {
            return false;
        }
    }

    @Test
    void aGazePlayFolderThatIsItselfALinkIsAccepted() throws IOException {
        Path moved = Files.createDirectories(home.resolve("other-disk/GazePlay"));
        Files.createDirectories(moved.resolve("profiles/Léo"));
        try {
            Files.createSymbolicLink(home.resolve("GazePlay"), moved);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }

        assertThat(Profiles.named(home, "Léo")).isPresent();
    }

    @Test
    void thePictureRecordedByV1IsUsed() throws IOException {
        Profile profile = Profiles.named(home, "Léo").orElseThrow();
        Path picture = Files.createDirectories(profile.directory()).resolve("photo.png");
        Files.write(picture, new byte[] {1});

        assertThat(Profiles.picture(profile, picture.toString())).contains(picture);
    }

    @Test
    void aPictureMovedWithTheHomeFolderIsFoundInTheProfileFolder() throws IOException {
        Profile profile = Profiles.named(home, "Léo").orElseThrow();
        Path picture = Files.createDirectories(profile.directory()).resolve("photo.png");
        Files.write(picture, new byte[] {1});

        assertThat(Profiles.picture(profile, "/home/old/GazePlay/profiles/Léo/photo.png")).contains(picture);
    }

    @Test
    void aPictureOutsideTheGazePlayFolderIsNotRead() throws IOException {
        Profile profile = Profiles.named(home, "Léo").orElseThrow();
        Path outside = Files.createDirectories(home.resolve("elsewhere")).resolve("secret.png");
        Files.write(outside, new byte[] {1});

        assertThat(Profiles.picture(profile, outside.toString())).isEmpty();
        assertThat(Profiles.picture(profile, profile.directory().resolve("../../../elsewhere/secret.png").toString()))
            .isEmpty();
    }

    @Test
    void onlyPictureFilesAreRead() throws IOException {
        Profile profile = Profiles.named(home, "Léo").orElseThrow();
        Path notPicture = Files.createDirectories(profile.directory()).resolve("GazePlay.properties");
        Files.writeString(notPicture, "A=b");

        assertThat(Profiles.picture(profile, notPicture.toString())).isEmpty();
        assertThat(Profiles.picture(profile, "")).isEmpty();
        assertThat(Profiles.picture(profile, null)).isEmpty();
    }
}
