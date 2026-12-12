package net.gazeplay.core.session;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * The file dialog of {@link net.gazeplay.sdk.Caregiver#chooseImage} and {@link net.gazeplay.sdk.Caregiver#chooseFile}:
 * the system's dialog ({@link #SYSTEM}), or a scripted choice in tests.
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

    /** The system's file dialog ({@link FileChooser}), filtered on the extensions (lower and upper case). */
    FileChoice SYSTEM = (owner, title, filterName, extensions) -> {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        List<String> patterns = extensions.stream()
            .flatMap(extension -> java.util.stream.Stream.of("*." + extension,
                "*." + extension.toUpperCase(java.util.Locale.ROOT)))
            .toList();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(filterName, patterns));
        File file = chooser.showOpenDialog(owner);
        return Optional.ofNullable(file).map(File::toPath);
    };
}
