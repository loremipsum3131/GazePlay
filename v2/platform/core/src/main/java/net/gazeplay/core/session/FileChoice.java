package net.gazeplay.core.session;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The file dialogs of {@link net.gazeplay.sdk.Caregiver}: the system's dialogs ({@link #SYSTEM}), or a scripted
 * choice in tests.
 */
@FunctionalInterface
public interface FileChoice {

    /**
     * Shows the dialog over {@code owner} (modal: the JavaFX thread runs a nested event loop meanwhile) and returns
     * the chosen file, empty when cancelled. JavaFX thread.
     *
     * @param extensions lower-case extensions without dot, at least one
     */
    Optional<Path> choose(Window owner, String title, String filterName, List<String> extensions);

    /**
     * Shows the dialog to save a file over {@code owner}, offering {@code suggestedName}, and returns where to write,
     * empty when cancelled (the system's dialog asks before replacing an existing file). JavaFX thread, modal. By
     * default (tests), the same choice as {@link #choose}.
     *
     * @param extension lower-case extension without dot of the file written
     */
    default Optional<Path> chooseSave(Window owner, String title, String suggestedName, String filterName,
                                      String extension) {
        return choose(owner, title, filterName, List.of(extension));
    }

    /** The system's file dialogs ({@link FileChooser}), filtered on the extensions (lower and upper case). */
    FileChoice SYSTEM = new FileChoice() {
        @Override
        public Optional<Path> choose(Window owner, String title, String filterName, List<String> extensions) {
            FileChooser chooser = chooser(title, filterName, extensions);
            File file = chooser.showOpenDialog(owner);
            return Optional.ofNullable(file).map(File::toPath);
        }

        @Override
        public Optional<Path> chooseSave(Window owner, String title, String suggestedName, String filterName,
                                         String extension) {
            FileChooser chooser = chooser(title, filterName, List.of(extension));
            chooser.setInitialFileName(suggestedName);
            File file = chooser.showSaveDialog(owner);
            return Optional.ofNullable(file).map(File::toPath);
        }

        private FileChooser chooser(String title, String filterName, List<String> extensions) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(title);
            List<String> patterns = extensions.stream()
                .flatMap(extension -> Stream.of("*." + extension, "*." + extension.toUpperCase(Locale.ROOT)))
                .toList();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(filterName, patterns));
            return chooser;
        }
    };
}
