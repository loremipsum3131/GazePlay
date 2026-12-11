package net.gazeplay.sdk.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Compiles small game sources with the processor and checks the result. */
class GameProcessorTest {

    @TempDir
    Path work;

    private record Result(boolean success, List<String> errors, Path classes) {
    }

    private Result compile(String source, String... options) throws IOException {
        Path src = work.resolve("src/demo/Demo.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, source, StandardCharsets.UTF_8);
        Path classes = Files.createDirectories(work.resolve("classes"));

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        List<String> args = new ArrayList<>(List.of(
            "-classpath", System.getProperty("java.class.path"),
            "-d", classes.toString(), "-proc:full"));
        args.addAll(List.of(options));
        try (StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            JavaCompiler.CompilationTask task = compiler.getTask(null, files, diagnostics, args, null,
                files.getJavaFileObjects(src));
            task.setProcessors(List.of(new GameProcessor()));
            boolean success = task.call();
            List<String> errors = diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getMessage(Locale.ROOT))
                .collect(Collectors.toList());
            return new Result(success, errors, classes);
        }
    }

    private static String game(String modifiers, String id, String body) {
        return """
            package demo;
            import net.gazeplay.sdk.*;
            @GazePlayGame(id = "%s", category = GameCategory.ACTION_REACTION)
            %s class Demo implements Game<NoVariant> {
                %s
                @Override public void start(GameContext context, NoVariant variant) { }
            }
            """.formatted(id, modifiers, body);
    }

    @Test
    void registersAValidGame() throws IOException {
        Result result = compile(game("public final", "demo-game", ""));

        assertThat(result.errors()).isEmpty();
        assertThat(result.success()).isTrue();
        assertThat(Files.readString(result.classes().resolve(GameProcessor.SERVICE_FILE)))
            .isEqualTo("demo.Demo\n");
        assertThat(Files.readString(result.classes().resolve(GameProcessor.IDS_FILE))).isEqualTo("demo-game\n");
    }

    @Test
    void acceptsAnIdPrefixedByTheModuleName() throws IOException {
        Result result = compile(game("public final", "bubbles-portrait", ""), "-Agazeplay.gameId=bubbles");

        assertThat(result.errors()).isEmpty();
    }

    @Test
    void rejectsANonFinalClass() throws IOException {
        Result result = compile(game("public", "demo", ""));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("public final"));
    }

    @Test
    void rejectsAnInvalidId() throws IOException {
        Result result = compile(game("public final", "Demo_Game", ""));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("Invalid game id"));
    }

    @Test
    void rejectsAMissingNoArgConstructor() throws IOException {
        Result result = compile(game("public final", "demo", "public Demo(int level) { }"));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("no-argument constructor"));
    }

    @Test
    void rejectsVariantsThatDoNotMatchTheGameType() throws IOException {
        Result result = compile("""
            package demo;
            import net.gazeplay.sdk.*;
            @GazePlayGame(id = "demo", category = GameCategory.ACTION_REACTION)
            public final class Demo implements Game<Demo.Level> {
                public enum Level { EASY }
                @Override public void start(GameContext context, Level variant) { }
            }
            """);

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("does not match"));
    }

    @Test
    void rejectsAnIdDifferentFromTheModuleName() throws IOException {
        Result result = compile(game("public final", "bubbly", ""), "-Agazeplay.gameId=bubbles");

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("module directory name"));
    }

    @Test
    void recordsTheGameWhoseResourcesAreShared() throws IOException {
        Result result = compile(sharing("bubbles-portrait", "bubbles"), "-Agazeplay.gameId=bubbles");

        assertThat(result.errors()).isEmpty();
        assertThat(Files.readString(result.classes().resolve(GameProcessor.IDS_FILE)))
            .isEqualTo("bubbles-portrait bubbles\n");
    }

    @Test
    void rejectsSharingTheResourcesOfAnotherModule() throws IOException {
        Result result = compile(sharing("space-shooter", "space"), "-Agazeplay.gameId=space-shooter");

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("must be the module name"));
    }

    @Test
    void rejectsSharingWithAnUnrelatedId() throws IOException {
        Result result = compile(sharing("bubbles-portrait", "creampie"));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("must be the module name"));
    }

    @Test
    void acceptsSeveralCategories() throws IOException {
        Result result = compile(categories("{GameCategory.SELECTION, GameCategory.MEMORIZATION}"));

        assertThat(result.errors()).isEmpty();
        assertThat(result.success()).isTrue();
    }

    @Test
    void rejectsNoCategory() throws IOException {
        Result result = compile(categories("{}"));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("at least one category"));
    }

    @Test
    void rejectsARepeatedCategory() throws IOException {
        Result result = compile(categories("{GameCategory.SELECTION, GameCategory.SELECTION}"));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("repeats a category"));
    }

    private static String categories(String categories) {
        return """
            package demo;
            import net.gazeplay.sdk.*;
            @GazePlayGame(id = "demo", category = %s, priority = 2, absolutePriority = 1)
            public final class Demo implements Game<NoVariant> {
                @Override public void start(GameContext context, NoVariant variant) { }
            }
            """.formatted(categories);
    }

    private static String sharing(String id, String shared) {
        return """
            package demo;
            import net.gazeplay.sdk.*;
            @GazePlayGame(id = "%s", sharesResourcesWith = "%s", category = GameCategory.ACTION_REACTION)
            public final class Demo implements Game<NoVariant> {
                @Override public void start(GameContext context, NoVariant variant) { }
            }
            """.formatted(id, shared);
    }
}
