package net.gazeplay.core.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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

    @Test
    void aLinkedFolderIsNotAProfile() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("elsewhere"));
        try {
            Files.createSymbolicLink(profiles().resolve("Linked"), elsewhere);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }

        assertThat(Profiles.list(home)).isEmpty();
        assertThat(Profiles.named(home, "Linked")).as("named, not only listed").isEmpty();
    }

    @Test
    void aLinkedProfilesFolderLeadsToNoProfile() throws IOException {
        Path elsewhere = Files.createDirectories(home.resolve("elsewhere"));
        Files.createDirectories(elsewhere.resolve("Léo"));
        Files.createDirectories(Profiles.gazePlayFolder(home));
        try {
            Files.createSymbolicLink(Profiles.profilesFolder(home), elsewhere);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }

        assertThat(Profiles.named(home, "Léo")).isEmpty();
        assertThat(Profiles.named(home, "Newcomer")).as("not created yet, but through the link").isEmpty();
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
