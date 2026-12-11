#!/usr/bin/env python3
"""Mesure le démarrage de GazePlay : temps jusqu'à l'apparition de la fenêtre et mémoire (RSS).

L'application est TOUJOURS lancée avec un dossier personnel jetable (`-Duser.home=<tmp>`) pour ne
jamais lire ni écrire le vrai `~/GazePlay` de la personne qui mesure.

Linux/X11 uniquement (utilise `xwininfo` et /proc). Usage :
    ./gradlew installDist
    python3 -I scripts/measure/startup.py --lib build/install/gazeplay/lib [--runs 3] [--settle 15] [--json]
    python3 -I scripts/measure/startup.py --lib ... --args "--game Creampie"   # lancement direct d'un jeu
"""
from __future__ import annotations

import argparse
import json
import os
import shutil
import signal
import statistics
import subprocess
import sys
import tempfile
import time
from pathlib import Path

MAIN_CLASS = "net.gazeplay.GazePlayLauncher"
JVM_OPTS = ["-Xms256m", "-Xmx1g", "--add-exports=javafx.base/com.sun.javafx.collections=ALL-UNNAMED",
            "-Dlogging.appender.console.level=OFF"]


def descendants(pid: int) -> list[int]:
    children = []
    for proc in Path("/proc").iterdir():
        if not proc.name.isdigit():
            continue
        try:
            stat = (proc / "stat").read_text()
            ppid = int(stat.rsplit(")", 1)[1].split()[1])
        except (OSError, IndexError, ValueError):
            continue
        if ppid == pid:
            child = int(proc.name)
            children.append(child)
            children.extend(descendants(child))
    return children


def rss_mb(pids: list[int]) -> float:
    total_kb = 0
    for pid in pids:
        try:
            for line in Path(f"/proc/{pid}/status").read_text().splitlines():
                if line.startswith("VmRSS:"):
                    total_kb += int(line.split()[1])
        except OSError:
            pass
    return total_kb / 1024


def window_visible(title_fragment: str) -> bool:
    out = subprocess.run(["xwininfo", "-root", "-tree"], capture_output=True, text=True).stdout
    return any(title_fragment in line and "1x1" not in line for line in out.splitlines())


def one_run(java: str, lib: Path, extra_args: list[str], settle: float, timeout: float, title: str,
            mute: bool, main_class: str = MAIN_CLASS, jvm_opts: list[str] | None = None) -> dict:
    home = Path(tempfile.mkdtemp(prefix="gazeplay-measure-home-"))
    if mute:
        config_dir = home / "GazePlay"
        config_dir.mkdir()
        (config_dir / "GazePlay.properties").write_text("MUSIC_VOLUME=0.0\nEFFECTS_VOLUME=0.0\n")
    cmd = [java, f"-Duser.home={home}", *(JVM_OPTS if jvm_opts is None else jvm_opts),
           "-cp", f"{lib}/*", main_class, *extra_args]
    start = time.monotonic()
    proc = subprocess.Popen(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
    window_at = None
    peak = 0.0
    try:
        while time.monotonic() - start < timeout:
            if proc.poll() is not None:
                break
            peak = max(peak, rss_mb([proc.pid, *descendants(proc.pid)]))
            if window_at is None and window_visible(title):
                window_at = time.monotonic() - start
            if window_at is not None and time.monotonic() - start >= window_at + settle:
                break
            time.sleep(0.25)
        settled = rss_mb([proc.pid, *descendants(proc.pid)])
        return {"window_s": round(window_at, 2) if window_at else None,
                "rss_settled_mb": round(settled), "rss_peak_mb": round(max(peak, settled)),
                "exit_code": proc.poll()}
    finally:
        try:
            stop(proc)
        finally:
            shutil.rmtree(home, ignore_errors=True)


def stop(proc: subprocess.Popen) -> None:
    """Stops the whole process group (GazePlay may have started child JVMs), even if it already exited."""
    for sig, wait_s in ((signal.SIGTERM, 10), (signal.SIGKILL, 5)):
        try:
            os.killpg(proc.pid, sig)
        except ProcessLookupError:
            return
        try:
            proc.wait(timeout=wait_s)
            return
        except subprocess.TimeoutExpired:
            continue


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--lib", type=Path, required=True, help="dossier contenant les jars (installDist)")
    ap.add_argument("--java", default=shutil.which("java") or "java", help="exécutable java (ex. lib/jre/bin/java de la distribution)")
    ap.add_argument("--runs", type=int, default=3)
    ap.add_argument("--settle", type=float, default=15.0, help="secondes de stabilisation après la fenêtre")
    ap.add_argument("--timeout", type=float, default=120.0)
    # Guillemets inclus : xwininfo affiche les titres entre guillemets, ce qui exclut "GazePlay News".
    ap.add_argument("--title", default='"GazePlay"', help="fragment du titre de fenêtre attendu (avec guillemets)")
    ap.add_argument("--args", default="", help="arguments passés à GazePlay")
    ap.add_argument("--mute", action="store_true", help="volumes à 0 dans la configuration jetable")
    ap.add_argument("--main", default=MAIN_CLASS, help="classe principale (v2 : net.gazeplay.app.Launcher)")
    ap.add_argument("--jvm-opts", default=None, help="options JVM séparées par des espaces (remplacent celles de v1)")
    ap.add_argument("--json", action="store_true")
    a = ap.parse_args()
    if not os.environ.get("DISPLAY"):
        print("DISPLAY absent : mesure impossible sans affichage (utiliser xvfb-run).", file=sys.stderr)
        return 2
    runs = [one_run(a.java, a.lib.resolve(), a.args.split(), a.settle, a.timeout, a.title, a.mute, a.main,
                   None if a.jvm_opts is None else a.jvm_opts.split()) for _ in range(a.runs)]
    ok = [r for r in runs if r["window_s"] is not None]
    summary = {
        "runs": runs,
        "window_s_median": statistics.median(r["window_s"] for r in ok) if ok else None,
        "rss_settled_mb_median": statistics.median(r["rss_settled_mb"] for r in ok) if ok else None,
        "rss_peak_mb_max": max((r["rss_peak_mb"] for r in runs), default=None),
    }
    if a.json:
        print(json.dumps(summary, indent=2))
    else:
        for i, r in enumerate(runs, 1):
            print(f"run {i}: fenêtre {r['window_s']} s, RSS stabilisé {r['rss_settled_mb']} Mo, pic {r['rss_peak_mb']} Mo")
        print(f"médiane : fenêtre {summary['window_s_median']} s, RSS {summary['rss_settled_mb_median']} Mo ; "
              f"pic max {summary['rss_peak_mb_max']} Mo")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
