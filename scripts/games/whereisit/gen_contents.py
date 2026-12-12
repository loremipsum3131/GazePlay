"""Generates logic/Contents.java (pictures by folder, v1 variants.json) for the whereisit module.

Run from the repository root after the resources of v2/games/whereisit are in place, with GAZEPLAY_V1 naming a
checkout of GazePlay 1.x (default: .v1, made with `git worktree add .v1 developMain`).
"""
import json
import os

REPO = os.getcwd()
V1 = os.environ.get("GAZEPLAY_V1", os.path.join(REPO, ".v1"))
DATA = os.path.join(V1, "gazeplay-games/src/main/resources/data")
RES = os.path.join(REPO, "v2/games/whereisit/src/main/resources/games")
OUT = os.path.join(REPO, "v2/games/whereisit/src/main/java/net/gazeplay/games/whereisit/logic/Contents.java")
IMAGE_EXTENSIONS = (".jpg", ".jpeg", ".png", ".gif", ".bmp", ".wbmp")
GAMES = ["whereisit-animal", "whereisit-color", "whereisit-flag", "whereisit-letter", "whereisit-number",
         "whereisit-shape", "whereisit-sound", "whereisit-odd-one-out"]
LEGACY = {"whereIsTheAnimal": "whereisit-animal", "whereIsTheColor": "whereisit-color",
          "whereIsTheFlag": "whereisit-flag", "whereIsTheLetter": "whereisit-letter",
          "whereIsTheShape": "whereisit-shape", "whereIsTheSound": "whereisit-sound"}


def q(text):
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def folders(game):
    root = os.path.join(RES, game)
    result = {}
    for directory, _, files in os.walk(root):
        rel = os.path.relpath(directory, root).replace(os.sep, "/")
        if not (rel == "images" or rel.startswith("images/") or rel.startswith("dynamic/images")):
            continue
        pictures = sorted(f for f in files if f.lower().endswith(IMAGE_EXTENSIONS))
        if pictures:
            result[rel] = pictures
    return dict(sorted(result.items()))


def main():
    lines = [
        "package net.gazeplay.games.whereisit.logic;",
        "",
        "import java.util.List;",
        "import java.util.Map;",
        "",
        "import static java.util.Map.entry;",
        "",
        "/**",
        " * Contents of the games, generated from the resources of this module and the v1 {@code variants.json}",
        " * files: the SDK cannot list a resource folder (v1 scanned the class path with Reflections). Kept in step",
        " * with the resources by {@code ContentsTest}. Do not edit by hand: regenerate with",
        " * {@code python3 -I scripts/games/whereisit/gen_contents.py} from the repository root.",
        " */",
        "final class Contents {",
        "",
        "    /** Picture files by folder (relative to the game's resource folder), for each game. */",
        "    static final Map<String, Map<String, List<String>>> PICTURES = Map.of(",
    ]
    game_entries = []
    for game in GAMES:
        entries = []
        for folder, files in folders(game).items():
            entries.append(f"            entry({q(folder)}, List.of({', '.join(q(f) for f in files)}))")
        game_entries.append(f"        {q(game)}, Map.ofEntries(\n" + ",\n".join(entries) + ")")
    lines.append(",\n".join(game_entries) + ");")
    lines += [
        "",
        "    /**",
        "     * v1 {@code variants.json}: for each game, the folder names of each v1 variant. One correction: v1 listed",
        "     * \"greater flamingo\" for the folder \"greaterflamingo\", so the flamingo never appeared and \"3x3 Birds\"",
        "     * (9 cards, 8 folders) failed to start.",
        "     */",
        "    static final Map<String, Map<String, List<String>>> VARIANTS = Map.of(",
    ]
    variant_entries = []
    for legacy, game in LEGACY.items():
        with open(os.path.join(DATA, legacy, "variants.json"), encoding="utf-8") as f:
            data = json.load(f)
        data = {k: ["greaterflamingo" if v == "greater flamingo" else v for v in vs] for k, vs in data.items()}
        entries = [f"            entry({q(name)}, List.of({', '.join(q(v) for v in values)}))"
                   for name, values in data.items()]
        variant_entries.append(f"        {q(game)}, Map.ofEntries(\n" + ",\n".join(entries) + ")")
    lines.append(",\n".join(variant_entries) + ");")
    lines += [
        "",
        "    private Contents() {",
        "    }",
        "}",
        "",
    ]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


if __name__ == "__main__":
    main()
