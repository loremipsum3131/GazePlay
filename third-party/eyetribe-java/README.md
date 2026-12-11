# EyeTribe Java client SDK (vendored)

- Upstream: https://github.com/EyeTribe/tet-java-client, tag `v.0.9.77.1` (2016-11-23), module `sdk/`
- Source archive SHA-256: `4ff2a8dac5c46b96278301cea191c874ca4283fac715eaea247049f68cbda0be`
  (`https://codeload.github.com/EyeTribe/tet-java-client/tar.gz/refs/tags/v.0.9.77.1`)
- License: BSD-2-Clause (see `LICENSE`), compatible with GazePlay's GPL-3.0.

## Why it is vendored

GazePlay depended on `com.theeyetribe:eyetribe-java:0.9.77`, which was only published on
JCenter. JCenter is shut down, so a clean build could no longer resolve it. Version 0.9.77.1
only adds default enum states and a network-state fix on top of 0.9.77.

## Rules

- Do not modify these sources. If a change is ever required, document it here.
- EyeTribe support is legacy: its future is an open decision (see `docs/refonte/ROADMAP.md`).
