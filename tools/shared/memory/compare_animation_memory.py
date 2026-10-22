"""Repeat actual GeckoLib animation memory measurements in isolated JVMs.

Uses existing writeCheckClasspath output. Does not modify runtime assets or game
configuration. All numerical results, logs and compiler inputs stay under build/.
"""

import argparse
import ctypes
from ctypes import wintypes
import hashlib
import json
from pathlib import Path
import statistics
import subprocess
import time
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[3]
PLATFORMS = {
    "forge": ("1.20.1-forge", Path("C:/Program Files/Java/jdk-17.0.5")),
    "neoforge": ("1.21.1-neoforge", Path("C:/Program Files/Java/graalvm-jdk-21.0.5+9.1")),
}
VM = ["-Xms256M", "-Xmx6G", "-XX:+UseG1GC", "-XX:+UseCompressedOops", "-XX:+UseCompressedClassPointers"]


class ProcessMemory(ctypes.Structure):
    _fields_ = [("cb", wintypes.DWORD), ("PageFaultCount", wintypes.DWORD)] + [
        (name, ctypes.c_size_t) for name in ("PeakWorkingSetSize", "WorkingSetSize", "QuotaPeakPagedPoolUsage",
        "QuotaPagedPoolUsage", "QuotaPeakNonPagedPoolUsage", "QuotaNonPagedPoolUsage",
        "PagefileUsage", "PeakPagefileUsage", "PrivateUsage")]


MEMORY = ctypes.WinDLL("psapi").GetProcessMemoryInfo
MEMORY.argtypes = [wintypes.HANDLE, ctypes.POINTER(ProcessMemory), wintypes.DWORD]
MEMORY.restype = wintypes.BOOL


def save(path, data):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def argfile(path, values):
    path.write_text("\n".join('"' + str(v).replace("\\", "/").replace('"', '\\"') + '"' for v in values) + "\n", encoding="utf-8")


def launch(java, args, folder, identity):
    args_path = folder / f"{identity}.args"
    argfile(args_path, args)
    max_working_set = max_private = max_commit = 0
    started = time.perf_counter()
    with (folder / f"{identity}.log").open("wb") as log:
        process = subprocess.Popen([str(java), "@" + args_path.relative_to(ROOT).as_posix()], cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
        while process.poll() is None:
            usage = ProcessMemory()
            usage.cb = ctypes.sizeof(usage)
            if MEMORY(wintypes.HANDLE(int(process._handle)), ctypes.byref(usage), usage.cb):
                max_working_set = max(max_working_set, usage.PeakWorkingSetSize)
                max_private = max(max_private, usage.PrivateUsage)
                max_commit = max(max_commit, usage.PeakPagefileUsage)
            time.sleep(0.05)
    counters = {"peak_working_set_bytes": max_working_set, "sampled_peak_private_bytes": max_private,
                "peak_process_commit_bytes": max_commit, "sample_ms": 50,
                "process_seconds": time.perf_counter() - started, "exit_code": process.returncode}
    save(folder / f"{identity}.process.json", counters)
    if process.returncode != 0:
        raise RuntimeError(f"{identity} failed: {(folder / (identity + '.log')).read_text(errors='replace')[-6000:]}")
    return counters


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--backup", type=Path, default=Path("backups/animations/20261011T220631.692767Z"))
    parser.add_argument("--output", type=Path, default=Path("build/animation-memory/equal-io"))
    parser.add_argument("--repeats", type=int, default=3)
    parser.add_argument("--platform", choices=["forge", "neoforge", "all"], default="all")
    args = parser.parse_args()
    folder = (ROOT / args.output).resolve()
    folder.mkdir(parents=True, exist_ok=True)
    backup = (ROOT / args.backup).resolve()
    expected = (backup / "animations-original.zip.sha256").read_text().split()[0]
    if hashlib.sha256((backup / "animations-original.zip").read_bytes()).hexdigest() != expected:
        raise ValueError("Backup checksum differs")
    original_directory = folder / "input-original"
    compression = json.loads((backup / "compression-report.json").read_text(encoding="utf-8"))
    with ZipFile(backup / "animations-original.zip") as archive:
        for row in compression["files"]:
            destination = (original_directory / row["path"]).resolve()
            if not destination.is_relative_to(original_directory):
                raise ValueError("Original path outside isolated input directory")
            raw = archive.read(row["path"])
            if hashlib.sha256(raw).hexdigest() != row["original_sha256"]:
                raise ValueError("Original member checksum differs")
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(raw)
    vm = VM + ["-Delder.memory.originalDirectory=" + original_directory.as_posix()]
    print("Both inputs use local files; exact originals extracted and verified before measurement", flush=True)
    platforms = PLATFORMS if args.platform == "all" else {args.platform: PLATFORMS[args.platform]}
    classpaths = {}
    for name, (version, jdk) in platforms.items():
        cp = (ROOT / f"versions/{version}/build/checks/runtime-classpath.txt").read_text().strip()
        classes = folder / f"classes-{name}"
        classes.mkdir(exist_ok=True)
        compile_args = folder / f"javac-{name}.args"
        argfile(compile_args, ["-proc:none", "-encoding", "UTF-8", "--release", "17" if name == "forge" else "21",
            "-cp", cp, "-d", classes, "tools/shared/memory/AnimationMemoryBenchmark.java"])
        subprocess.run([str(jdk / "bin/javac.exe"), "@" + compile_args.relative_to(ROOT).as_posix()], cwd=ROOT, check=True)
        classpaths[name] = str(classes) + ";" + cp
        identity = f"smoke-{name}"
        launch(jdk / "bin/java.exe", vm + ["-cp", classpaths[name], "AnimationMemoryBenchmark", "current", backup,
            folder / f"{identity}.json", "1"], folder, identity)
        print(f"Actual {version} loader smoke check passed", flush=True)
    runs = []
    for repeat in range(1, args.repeats + 1):
        for name, (version, jdk) in platforms.items():
            variants = ("original", "current") if repeat % 2 else ("current", "original")
            for variant in variants:
                identity = f"{name}-{variant}-{repeat}"
                print(f"Measuring {identity}: 137 animation resources in a fresh JVM", flush=True)
                gc_log = (folder / f"{identity}.gc.log").relative_to(ROOT).as_posix()
                counters = launch(jdk / "bin/java.exe", vm + [f"-Xlog:gc:file={gc_log}", "-cp", classpaths[name],
                    "AnimationMemoryBenchmark", variant, backup, folder / f"{identity}.json"], folder, identity)
                row = json.loads((folder / f"{identity}.json").read_text())
                row.update(platform=name, version=version, repeat=repeat, process=counters)
                runs.append(row)
                print(f"{identity}: retained animation heap {row['net_animation_heap_bytes'] / 2**20:.2f} MiB; "
                      f"sampled heap peak {row['sampled_peak_heap_bytes'] / 2**20:.2f} MiB", flush=True)
                save(folder / "runs.json", runs)
    metrics = ["net_animation_heap_bytes", "sampled_peak_heap_bytes", "loading_thread_allocated_bytes", "loading_ms", "loading_gc_count", "loading_gc_ms"]
    summary = {}
    for name in platforms:
        summary[name] = {}
        for metric in metrics:
            values = {variant: [r[metric] for r in runs if r["platform"] == name and r["variant"] == variant] for variant in ("original", "current")}
            old, new = statistics.median(values["original"]), statistics.median(values["current"])
            summary[name][metric] = {"original_median": old, "current_median": new,
                "reduction_percent": 100 * (1 - new / old) if old else None,
                "original_range": [min(values["original"]), max(values["original"])],
                "current_range": [min(values["current"]), max(values["current"])]}
        for metric in ("peak_working_set_bytes", "sampled_peak_private_bytes", "peak_process_commit_bytes"):
            values = {variant: [r["process"][metric] for r in runs if r["platform"] == name and r["variant"] == variant] for variant in ("original", "current")}
            old, new = statistics.median(values["original"]), statistics.median(values["current"])
            summary[name][metric] = {"original_median": old, "current_median": new, "reduction_percent": 100 * (1 - new / old) if old else None,
                "original_range": [min(values["original"]), max(values["original"])], "current_range": [min(values["current"]), max(values["current"])]}
    output = {"method": "Actual production GeckoLib baked adapters; same 137 resources; both variants read exact verified local files; backup extraction excluded; separate JVM per variant and trial; interleaved A/B order; warm baseline and settled explicit full-GC retained heap; serial loading.",
              "limitations": "Animation-only isolated JVM. Excludes world, GPU, arenas and server pose caches. Peak depends on GC and concurrency; not a Minecraft process total or gameplay FPS measurement. Native counters are process-specific Windows measurements.",
              "vm_flags": VM, "repeats": args.repeats, "backup_archive_sha256": expected,
              "benchmark_sha256": hashlib.sha256((ROOT / "tools/shared/memory/AnimationMemoryBenchmark.java").read_bytes()).hexdigest(),
              "summary": summary, "runs": runs}
    save(folder / "summary.json", output)
    print(json.dumps(summary, indent=2), flush=True)


if __name__ == "__main__":
    main()
