package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the generated {@link Contents} against the resources of the module, and that every sound and text a
 * round may ask for is there.
 */
class ContentsTest {

    @Test
    void picturesListTheResourceFoldersExactly() throws IOException, URISyntaxException {
        for (Map.Entry<String, Map<String, List<String>>> game : Contents.PICTURES.entrySet()) {
            Path root = resourceFolder(game.getKey());
            Map<String, List<String>> found = new TreeMap<>();
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    String relative = root.relativize(file).toString().replace('\\', '/');
                    boolean picture = relative.startsWith("images/") || relative.startsWith("dynamic/images/");
                    String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                    // v1 ImageUtils extensions.
                    boolean image = Stream.of(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".wbmp").anyMatch(name::endsWith);
                    if (picture && image) {
                        String folder = relative.substring(0, relative.lastIndexOf('/'));
                        found.computeIfAbsent(folder, key -> new ArrayList<>()).add(file.getFileName().toString());
                    }
                }
            }
            found.values().forEach(list -> list.sort(null));
            assertThat(new TreeMap<>(game.getValue())).as(game.getKey()).isEqualTo(found);
        }
    }

    @Test
    void everyFolderOfEveryTypeHasItsQuestionAndSpokenQuestions() throws IOException {
        for (GameType type : GameType.values()) {
            Properties english = texts(type.gameId(), "");
            for (int level = 1; level <= LevelAdapter.MAX_LEVEL; level++) {
                List<String> folders = new ArrayList<>(RoundPlanner.folders(type, level));
                if (type.kind() == GameType.Kind.DYNAMIC) {
                    folders.add(RoundPlanner.DYNAMIC_WINNER);
                }
                for (String folder : folders) {
                    String name = folder.substring(folder.lastIndexOf('/') + 1);
                    String key = switch (type.kind()) {
                        case ODD_ONE_OUT -> "question.odd";
                        case SOUNDS -> "question.listen";
                        case DYNAMIC -> "question.dynamic." + name;
                        default -> "question." + name;
                    };
                    assertThat(english.getProperty(key)).as(type + " " + key).isNotBlank();
                    assertSoundsExist(type, folder, name);
                }
            }
        }
    }

    @Test
    void theFrenchQuestionsAreTheV1Ones() throws IOException {
        assertThat(texts("whereisit-animal", "_fr").getProperty("question.bear")).isEqualTo("Où est l'ours ?");
        assertThat(texts("whereisit-animal", "_fr").getProperty("question.dynamic.cats")).isEqualTo("Où est le chat ?");
        // v1 crashed on the shifted columns of whereIsTheShape.csv; the texts are read in their intended columns.
        assertThat(texts("whereisit-shape", "").getProperty("question.arrow")).isEqualTo("Where is the arrow?");
        assertThat(texts("whereisit-shape", "_fr").getProperty("question.arrow")).isEqualTo("Où est la flèche ?");
        assertThat(texts("whereisit-sound", "").getProperty("question.listen")).isEqualTo("Listen to the sound");
        assertThat(texts("whereisit-odd-one-out", "").getProperty("question.odd")).isEqualTo("Find the odd one out");
    }

    @Test
    void theSharedCrossIsThere() {
        assertThat(ContentsTest.class.getResource("/games/whereisit/images/error.png")).isNotNull();
    }

    private static void assertSoundsExist(GameType type, String folder, String name) {
        if (type.kind() == GameType.Kind.ODD_ONE_OUT) {
            return;
        }
        if (type.kind() == GameType.Kind.SOUNDS) {
            assertThat(resource(type.gameId(), "sounds/" + name + ".mp3")).as(folder).isNotNull();
            return;
        }
        String root = type.kind() == GameType.Kind.DYNAMIC ? "dynamic/sounds" : "sounds";
        for (String language : List.of("fra", "eng", "chn")) {
            for (String voice : List.of("m", "w")) {
                String path = root + "/" + language + "/" + name + "." + voice + "." + language + ".mp3";
                if (type.gameId().equals("whereisit-shape") && path.equals("sounds/eng/nonagon.w.eng.mp3")) {
                    // Missing in v1 too (the file was named "nonagon.w.eg.mp3"): v1 played nothing.
                    assertThat(resource(type.gameId(), path)).isNull();
                    continue;
                }
                assertThat(resource(type.gameId(), path)).as(path).isNotNull();
            }
        }
    }

    private static URL resource(String gameId, String path) {
        return ContentsTest.class.getResource("/games/" + gameId + "/" + path);
    }

    private static Path resourceFolder(String gameId) throws URISyntaxException {
        URL url = ContentsTest.class.getResource("/games/" + gameId);
        assertThat(url).as(gameId).isNotNull();
        return Path.of(url.toURI());
    }

    private static Properties texts(String gameId, String suffix) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = ContentsTest.class.getResourceAsStream(
            "/games/" + gameId + "/i18n/messages" + suffix + ".properties")) {
            assertThat(in).as(gameId + suffix).isNotNull();
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        return properties;
    }
}
