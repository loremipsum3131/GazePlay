# GazePlay 2

GazePlay is a free suite of educational games driven by the eyes (Tobii eye trackers, or any software that moves the
mouse cursor from the gaze), for children and adults with multiple disabilities. More at
[gazeplay.net](https://gazeplay.net).

This branch holds **GazePlay 2**, a rewrite in progress (Java 25, JavaFX 25), and nothing else. GazePlay 1.x, the
version released today, lives on the `developMain` branch.

GazePlay 2 runs every game itself (no GazePlay 1.x inside) and shares the user folder of 1.x (`~/GazePlay`: settings,
profiles, statistics), so both versions can be installed side by side on the same computer.

## Build and run

Everything is in `v2/`; the JDK is downloaded by Gradle if needed.

```bash
cd v2
./gradlew check                                                         # build and all tests
./gradlew :app:run -PgazeplayHome=/tmp/gp-home --args="--windowed"     # run, with a throw-away user folder
./gradlew :app:packageDistribution                                      # installer of the current system
```

The JavaFX tests need a display (`xvfb-run` on CI). Installers for Windows (`.msi`), Linux (`.deb`, `.tar.gz`) and
macOS (`.dmg`) are built by the `GazePlay v2` GitHub workflow, each on its own system.

## Documentation

- [`docs/refonte/ROADMAP.md`](docs/refonte/ROADMAP.md): where the rewrite stands
- [`docs/refonte/ARCHITECTURE.md`](docs/refonte/ARCHITECTURE.md), [`GAME-SDK.md`](docs/refonte/GAME-SDK.md): modules and
  how to write a game
- [`docs/refonte/GAZE-COMPAT.md`](docs/refonte/GAZE-COMPAT.md): eye tracker compatibility contract
- [`docs/refonte/adr/`](docs/refonte/adr): architecture decisions

The rewrite documentation is in French.

## License

GPL-3.0, see [LICENSE](LICENSE).
