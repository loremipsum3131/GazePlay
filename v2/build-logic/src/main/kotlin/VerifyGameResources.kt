import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.CacheableTask
import java.util.Properties

/**
 * Checks the mandatory resources of each game of a module (GAME-SDK §2): thumbnail (≤ 300 kB, ADR-0007),
 * possibly shared with the module's main game (sharesResourcesWith), and the game's own English texts with
 * game.name and game.description. Game ids are read from
 * META-INF/gazeplay/games.list, written by the SDK annotation processor.
 */
@CacheableTask
abstract class VerifyGameResources : DefaultTask() {

    /** Compiled classes of the module (contains META-INF/gazeplay/games.list). */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val classesDirectory: DirectoryProperty

    /** src/main/resources of the module. */
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resourcesDirectory: DirectoryProperty

    /** Marker written on success, so that the task is up to date and cacheable. */
    @get:OutputFile
    abstract val marker: RegularFileProperty

    @TaskAction
    fun verify() {
        val idsFile = classesDirectory.get().asFile.resolve("META-INF/gazeplay/games.list")
        if (!idsFile.isFile) {
            throw GradleException("This module declares no game (no @GazePlayGame class)")
        }
        val resources = resourcesDirectory.asFile.orNull
            ?: throw GradleException("This game module has no src/main/resources directory")
        idsFile.readLines().filter { it.isNotBlank() }.forEach { line ->
            // "<id>" or "<id> <sharesResourcesWith>" (same lookup as GameDescriptor.resourceRoots()).
            val parts = line.trim().split(" ")
            val id = parts[0]
            val root = resources.resolve("games/$id")
            val roots = parts.map { resources.resolve("games/$it") }
            val thumbnail = roots.flatMap { dir -> listOf("thumbnail.jpg", "thumbnail.png").map { dir.resolve(it) } }
                .firstOrNull { it.isFile }
                ?: throw GradleException("Game $id: missing src/main/resources/games/$id/thumbnail.jpg (or .png)")
            if (thumbnail.length() > 300_000) {
                throw GradleException(
                    "Game $id: thumbnail ${thumbnail.name} is ${thumbnail.length() / 1000} kB, the limit is 300 kB (ADR-0007)")
            }
            val messages = root.resolve("i18n/messages.properties")
            if (!messages.isFile) {
                throw GradleException("Game $id: missing English texts src/main/resources/games/$id/i18n/messages.properties")
            }
            val keys = Properties().apply { messages.reader(Charsets.UTF_8).use { load(it) } }
            val missing = listOf("game.name", "game.description").filterNot { keys.containsKey(it) }
            if (missing.isNotEmpty()) {
                throw GradleException("Game $id: missing keys $missing in i18n/messages.properties")
            }
        }
        marker.get().asFile.writeText(idsFile.readText())
    }
}
