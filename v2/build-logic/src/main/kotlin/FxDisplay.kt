import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

/**
 * The display used by JavaFX tests (one screen, one pointer, shared by every module). Test tasks that use it
 * run one at a time: two game test suites on the same display move the same pointer, which is a gaze
 * channel in mouse mode, and select each other's targets.
 */
abstract class FxDisplay : BuildService<BuildServiceParameters.None>
