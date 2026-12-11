#!/usr/bin/env python3
"""Planche contact avant/après pour valider visuellement une optimisation d'images.

Usage :
    python3 -I scripts/assets/contact-sheet.py --before <dossier_ref> --after <dossier_optim> --out planche.png [--limit 10]

Les fichiers sont appariés par chemin relatif (extension ignorée). Les paires sont
triées par gain de poids décroissant. Nécessite Pillow.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

from PIL import Image, ImageDraw

IMAGE_EXT = {".png", ".jpg", ".jpeg", ".gif", ".bmp"}
THUMB = 480


def index(root: Path) -> dict[str, Path]:
    return {p.relative_to(root).with_suffix("").as_posix(): p
            for p in root.rglob("*") if p.suffix.lower() in IMAGE_EXT}


def thumb(path: Path) -> Image.Image:
    with Image.open(path) as im:
        im = im.convert("RGBA")
        im.thumbnail((THUMB, THUMB))
        canvas = Image.new("RGBA", (THUMB, THUMB), (40, 40, 40, 255))
        canvas.paste(im, ((THUMB - im.width) // 2, (THUMB - im.height) // 2), im)
        return canvas


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--before", type=Path, required=True)
    ap.add_argument("--after", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--limit", type=int, default=10)
    args = ap.parse_args()

    before, after = index(args.before), index(args.after)
    pairs = [(k, before[k], after[k]) for k in before.keys() & after.keys()]
    pairs.sort(key=lambda t: t[1].stat().st_size - t[2].stat().st_size, reverse=True)
    pairs = pairs[: args.limit]
    if not pairs:
        print("Aucune paire d'images correspondante.", file=sys.stderr)
        return 1

    label_h = 28
    sheet = Image.new("RGBA", (THUMB * 2, (THUMB + label_h) * len(pairs)), (20, 20, 20, 255))
    draw = ImageDraw.Draw(sheet)
    for i, (key, b, a) in enumerate(pairs):
        y = i * (THUMB + label_h)
        sheet.paste(thumb(b), (0, y + label_h))
        sheet.paste(thumb(a), (THUMB, y + label_h))
        kb = lambda p: p.stat().st_size // 1024
        draw.text((6, y + 6), f"{key}  avant {kb(b)} Ko -> après {kb(a)} Ko", fill=(230, 230, 230, 255))
    sheet.convert("RGB").save(args.out)
    print(f"Planche écrite : {args.out} ({len(pairs)} paires)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
