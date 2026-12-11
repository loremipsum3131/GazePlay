package net.gazeplay.commons.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileExplorerTest {

    private static final File FILE_WITH_SPACES = new File("/home/user/My Stats/session 1.png");

    @Test
    void revealOnWindowsPassesThePathAsASeparateArgument() {
        List<String> command = FileExplorer.commandToRevealFile("windows 11", FILE_WITH_SPACES).orElseThrow();

        assertTrue(command.get(0).endsWith("explorer.exe"));
        assertEquals(List.of("/select,", FILE_WITH_SPACES.getPath()), command.subList(1, 3));
    }

    @Test
    void revealOnMacUsesTheAbsoluteOpenCommand() {
        assertEquals(List.of("/usr/bin/open", "-R", FILE_WITH_SPACES.getPath()),
            FileExplorer.commandToRevealFile("mac os x", FILE_WITH_SPACES).orElseThrow());
    }

    @Test
    void revealOnLinuxHasNoNativeCommand() {
        assertTrue(FileExplorer.commandToRevealFile("linux", FILE_WITH_SPACES).isEmpty());
    }

    @Test
    void openDirectoryFallbackPerPlatform() {
        File dir = FILE_WITH_SPACES.getParentFile();
        List<String> windows = FileExplorer.commandToOpenDirectory("windows 10", dir).orElseThrow();
        List<String> linux = FileExplorer.commandToOpenDirectory("linux", dir).orElseThrow();

        assertTrue(windows.get(0).endsWith("explorer.exe"));
        assertEquals(dir.getPath(), windows.get(1));
        assertEquals(List.of("/usr/bin/open", dir.getPath()), FileExplorer.commandToOpenDirectory("mac os x", dir).orElseThrow());
        assertTrue(linux.get(0).endsWith("xdg-open"));
        assertEquals(dir.getPath(), linux.get(1));
    }

    /**
     * Only checks that a path is never split into several arguments or merged with the command:
     * quoting on Windows is done by {@link ProcessBuilder} itself.
     */
    @Test
    void pathWithShellCharactersStaysOneSeparateArgument() {
        File odd = new File("/tmp/a\" & calc.exe & \"b");
        List<String> command = FileExplorer.commandToOpenDirectory("windows 10", odd).orElseThrow();

        assertEquals(2, command.size());
        assertEquals(odd.getPath(), command.get(1));
    }

    @Test
    void isInsideRejectsPathsEscapingTheRoot(@TempDir File root) {
        assertTrue(FileExplorer.isInside(root, root));
        assertTrue(FileExplorer.isInside(root, new File(root, "profiles/alice/statistics")));
        assertFalse(FileExplorer.isInside(root, new File(root, "profiles/../../outside")));
        assertFalse(FileExplorer.isInside(root, new File(root.getPath() + "-sibling")));
    }
}
