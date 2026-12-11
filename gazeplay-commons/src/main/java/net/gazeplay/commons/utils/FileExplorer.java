package net.gazeplay.commons.utils;

import lombok.extern.slf4j.Slf4j;
import net.gazeplay.commons.utils.games.GazePlayDirectories;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Opens directories and reveals files in the operating system's file manager.
 * <p>
 * Commands are never built by string concatenation and never go through a shell: either
 * {@link Desktop} is used, or a {@link ProcessBuilder} with one argument per element and an
 * absolute executable path when one is known. Work is done on a background daemon thread because
 * {@link Desktop} calls can block and must not run on the JavaFX application thread.
 */
@Slf4j
public final class FileExplorer {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "gazeplay-file-explorer");
        thread.setDaemon(true);
        return thread;
    });

    private FileExplorer() {
    }

    /**
     * Opens {@code directory} in the file manager. A missing directory is created only when it is
     * inside the GazePlay folder; otherwise nothing is created.
     */
    public static void openDirectory(final File directory) {
        final File target = directory.getAbsoluteFile();
        EXECUTOR.execute(() -> {
            if (!target.isDirectory()) {
                if (!isInside(GazePlayDirectories.getGazePlayFolder(), target)) {
                    log.warn("Not creating {}: outside of the GazePlay folder", target);
                    return;
                }
                if (!target.mkdirs()) {
                    log.warn("Cannot create directory {}", target);
                    return;
                }
            }
            if (!openWithDesktop(target)) {
                commandToOpenDirectory(osName(), target).ifPresent(FileExplorer::run);
            }
        });
    }

    /**
     * Shows {@code file} selected in the file manager when the platform supports it,
     * otherwise opens its parent directory.
     */
    public static void revealFile(final File file) {
        if (file.getPath().isEmpty()) {
            log.warn("No file to reveal");
            return;
        }
        final File target = file.getAbsoluteFile();
        EXECUTOR.execute(() -> {
            Optional<List<String>> command = commandToRevealFile(osName(), target);
            if (command.isPresent()) {
                run(command.get());
                return;
            }
            if (browseWithDesktop(target)) {
                return;
            }
            File parent = target.getParentFile();
            if (parent != null && !openWithDesktop(parent)) {
                commandToOpenDirectory(osName(), parent).ifPresent(FileExplorer::run);
            }
        });
    }

    /**
     * Whether {@code candidate} is {@code root} or inside it, after resolving {@code ..} and links.
     */
    static boolean isInside(final File root, final File candidate) {
        try {
            String rootPath = root.getCanonicalPath();
            String candidatePath = candidate.getCanonicalPath();
            return candidatePath.equals(rootPath) || candidatePath.startsWith(rootPath + File.separator);
        } catch (IOException e) {
            log.warn("Cannot resolve {}", candidate, e);
            return false;
        }
    }

    /**
     * Native command that reveals a file, for platforms where {@link Desktop} cannot do it reliably.
     */
    static Optional<List<String>> commandToRevealFile(final String osName, final File file) {
        if (osName.contains("win")) {
            // "/select," and the path must be two separate arguments so that a path containing
            // spaces is quoted on its own.
            return Optional.of(List.of(windowsExplorer(), "/select,", file.getPath()));
        }
        if (osName.contains("mac")) {
            return Optional.of(List.of("/usr/bin/open", "-R", file.getPath()));
        }
        return Optional.empty();
    }

    /**
     * Native fallback used when {@link Desktop#open(File)} is unavailable.
     */
    static Optional<List<String>> commandToOpenDirectory(final String osName, final File directory) {
        if (osName.contains("win")) {
            return Optional.of(List.of(windowsExplorer(), directory.getPath()));
        }
        if (osName.contains("mac")) {
            return Optional.of(List.of("/usr/bin/open", directory.getPath()));
        }
        String xdgOpen = new File("/usr/bin/xdg-open").canExecute() ? "/usr/bin/xdg-open" : "xdg-open";
        return Optional.of(List.of(xdgOpen, directory.getPath()));
    }

    /**
     * Absolute path of the Windows file explorer, so that it is never looked up in the current directory.
     */
    static String windowsExplorer() {
        String systemRoot = System.getenv("SystemRoot");
        return systemRoot == null || systemRoot.isBlank() ? "explorer.exe" : systemRoot + "\\explorer.exe";
    }

    private static boolean openWithDesktop(final File directory) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            return false;
        }
        try {
            Desktop.getDesktop().open(directory);
            return true;
        } catch (IOException | RuntimeException e) {
            log.warn("Desktop cannot open {}", directory, e);
            return false;
        }
    }

    private static boolean browseWithDesktop(final File file) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
            return false;
        }
        try {
            Desktop.getDesktop().browseFileDirectory(file);
            return true;
        } catch (RuntimeException e) {
            log.warn("Desktop cannot reveal {}", file, e);
            return false;
        }
    }

    private static void run(final List<String> command) {
        try {
            new ProcessBuilder(command).inheritIO().start();
        } catch (IOException e) {
            log.warn("Cannot run {}", command, e);
        }
    }

    private static String osName() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    }
}
