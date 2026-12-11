import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat

/**
 * Downloads one file over HTTPS and keeps it only if its SHA-256 is the expected one (ADR-0006: no binary
 * enters the build unverified). Redirects to plain HTTP are not followed.
 */
abstract class VerifiedDownload : DefaultTask() {

    @get:Input
    abstract val url: Property<String>

    /** Expected SHA-256, 64 lowercase hex digits. */
    @get:Input
    abstract val sha256: Property<String>

    @get:OutputFile
    abstract val destination: RegularFileProperty

    @TaskAction
    fun download() {
        val uri = URI.create(url.get())
        if (uri.scheme != "https") {
            throw GradleException("Refusing to download $uri: HTTPS only")
        }
        val expected = sha256.get()
        if (!Regex("[0-9a-f]{64}").matches(expected)) {
            throw GradleException("Invalid SHA-256 for $uri: $expected")
        }
        val target = destination.get().asFile.toPath()
        Files.createDirectories(target.parent)
        val partial = target.resolveSibling(target.fileName.toString() + ".part")
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build()
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(10)).GET().build()
        logger.lifecycle("Downloading {}", uri)
        val response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial))
        if (response.statusCode() != 200) {
            Files.deleteIfExists(partial)
            throw GradleException("Cannot download $uri: HTTP ${response.statusCode()}")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(partial).use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = HexFormat.of().formatHex(digest.digest())
        if (actual != expected) {
            Files.deleteIfExists(partial)
            throw GradleException("SHA-256 mismatch for $uri: expected $expected, got $actual")
        }
        Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING)
    }
}
