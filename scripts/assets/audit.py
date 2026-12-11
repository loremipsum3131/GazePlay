#!/usr/bin/env python3
"""Audit des ressources GazePlay.

Produit un rapport JSON (ou texte) : poids par extension, fichiers les plus lourds,
images surdimensionnées, doublons (SHA-256), WAV convertibles et références
trouvées dans le code source.

Usage :
    python3 -I scripts/assets/audit.py <dossier> [--repo <racine>] [--json] [--max-px 1920] [--top 30]

Lecture seule : ce script ne modifie aucun fichier.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import sys
from collections import defaultdict
from pathlib import Path

IMAGE_EXT = {".png", ".jpg", ".jpeg", ".gif", ".bmp"}
AUDIO_EXT = {".mp3", ".wav", ".m4a", ".aac", ".aiff"}
CODE_EXT = {".java", ".json", ".css", ".fxml", ".properties", ".csv", ".gradle"}
SKIP_DIRS = {".git", "build", ".gradle", "node_modules", "out"}


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def image_size(path: Path):
    try:
        from PIL import Image  # import paresseux : PIL est optionnel
    except ImportError:
        return None
    try:
        with Image.open(path) as im:
            return im.size
    except Exception:  # fichier corrompu ou format non géré : on l'ignore dans l'audit
        return None


def walk(root: Path):
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            yield Path(dirpath) / name


def load_code_corpus(repo: Path) -> str:
    parts = []
    for p in walk(repo):
        if p.suffix in CODE_EXT and "/src/" in p.as_posix():
            try:
                parts.append(p.read_text(encoding="utf-8", errors="ignore"))
            except OSError:
                pass
    return "\n".join(parts)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("target", type=Path)
    ap.add_argument("--repo", type=Path, default=Path.cwd(), help="racine du dépôt (références code)")
    ap.add_argument("--json", action="store_true", help="sortie JSON")
    ap.add_argument("--max-px", type=int, default=1920)
    ap.add_argument("--top", type=int, default=30)
    ap.add_argument("--no-refs", action="store_true", help="ne pas chercher les références dans le code")
    args = ap.parse_args()

    target = args.target.resolve()
    if not target.is_dir():
        print(f"Dossier introuvable : {target}", file=sys.stderr)
        return 2

    files = [p for p in walk(target) if p.is_file()]
    by_ext = defaultdict(lambda: {"count": 0, "bytes": 0})
    by_hash = defaultdict(list)
    oversized, wavs = [], []

    for p in files:
        size = p.stat().st_size
        ext = p.suffix.lower()
        by_ext[ext]["count"] += 1
        by_ext[ext]["bytes"] += size
        if ext in IMAGE_EXT | AUDIO_EXT:
            by_hash[sha256(p)].append(p)
        if ext in IMAGE_EXT:
            dims = image_size(p)
            if dims and max(dims) > args.max_px:
                oversized.append({"path": str(p.relative_to(args.repo.resolve())) if p.is_relative_to(args.repo.resolve()) else str(p),
                                  "w": dims[0], "h": dims[1], "bytes": size})
        if ext == ".wav":
            wavs.append({"path": str(p), "bytes": size})

    dup_groups = [sorted(str(x) for x in g) for g in by_hash.values() if len(g) > 1]
    dup_wasted = sum(Path(g[0]).stat().st_size * (len(g) - 1) for g in dup_groups)

    unreferenced = []
    if not args.no_refs:
        corpus = load_code_corpus(args.repo.resolve())
        for p in files:
            if p.suffix.lower() in IMAGE_EXT | AUDIO_EXT and p.name not in corpus and p.stem not in corpus:
                unreferenced.append(str(p))

    top = sorted(files, key=lambda p: p.stat().st_size, reverse=True)[: args.top]
    report = {
        "target": str(target),
        "total_bytes": sum(v["bytes"] for v in by_ext.values()),
        "file_count": len(files),
        "by_extension": dict(sorted(by_ext.items(), key=lambda kv: -kv[1]["bytes"])),
        "largest": [{"path": str(p), "bytes": p.stat().st_size} for p in top],
        "oversized_images": sorted(oversized, key=lambda x: -x["bytes"]),
        "duplicates": {"groups": len(dup_groups), "wasted_bytes": dup_wasted, "items": dup_groups},
        "wav_files": wavs,
        "possibly_unreferenced": unreferenced if not args.no_refs else None,
    }

    if args.json:
        json.dump(report, sys.stdout, indent=2, ensure_ascii=False)
        print()
        return 0

    mb = lambda b: f"{b / 1_048_576:.1f} Mo"
    print(f"Cible : {target}\nTotal : {mb(report['total_bytes'])} ({len(files)} fichiers)\n")
    print("Par extension :")
    for ext, v in report["by_extension"].items():
        print(f"  {ext or '(aucune)':8} {v['count']:6} fichiers  {mb(v['bytes'])}")
    print(f"\nTop {args.top} :")
    for item in report["largest"]:
        print(f"  {mb(item['bytes']):>10}  {item['path']}")
    print(f"\nImages > {args.max_px}px : {len(oversized)} ({mb(sum(o['bytes'] for o in oversized))})")
    print(f"Doublons : {len(dup_groups)} groupes, {mb(dup_wasted)} gaspillés")
    print(f"WAV : {len(wavs)} ({mb(sum(w['bytes'] for w in wavs))})")
    if not args.no_refs:
        print(f"Possiblement non référencés : {len(unreferenced)} (heuristique par nom, à vérifier)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
