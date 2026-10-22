"""Read-only analysis of linear animation curves; never rewrites production assets.

Run from the repository root. Local channel errors are not world-space attachment
errors: hierarchy/skin/contact validation is still required before using reduced
curves in the game. Preserve first/last times and Euler values without wrapping.
"""

import argparse
from concurrent.futures import ProcessPoolExecutor
import hashlib
import json
import math
from pathlib import Path
import struct
import time


PROFILES = {
    "conservative": {"rotation": 0.01, "position": 0.001, "scale": 0.0001},
    "balanced": {"rotation": 0.05, "position": 0.005, "scale": 0.0005},
    "relaxed": {"rotation": 0.1, "position": 0.01, "scale": 0.001},
}


def simplify(times, values, tolerance):
    """Vector RDP, with an L-infinity bound at every original key time."""
    count = len(times)
    if count <= 2:
        return list(range(count)), 0.0
    keep = {0, count - 1}
    pending = [(0, count - 1)]
    while pending:
        first, last = pending.pop()
        if last <= first + 1:
            continue
        a, b = values[first], values[last]
        dx, dy, dz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        inverse = 1 / (times[last] - times[first])
        worst, split = tolerance, -1
        for index in range(first + 1, last):
            progress = (times[index] - times[first]) * inverse
            v = values[index]
            error = max(abs(v[0] - (a[0] + dx * progress)),
                        abs(v[1] - (a[1] + dy * progress)),
                        abs(v[2] - (a[2] + dz * progress)))
            if error > worst:
                worst, split = error, index
        if split >= 0:
            keep.add(split)
            pending.extend(((first, split), (split, last)))
    ordered = sorted(keep)
    # Independently measure the reconstructed channel, including all removed keys.
    maximum = 0.0
    for first, last in zip(ordered, ordered[1:]):
        a, b = values[first], values[last]
        inverse = 1 / (times[last] - times[first])
        for index in range(first + 1, last):
            progress = (times[index] - times[first]) * inverse
            v = values[index]
            maximum = max(maximum, *(abs(v[c] - (a[c] + (b[c] - a[c]) * progress)) for c in range(3)))
    if maximum > tolerance + 1e-10:
        raise AssertionError((maximum, tolerance))
    return ordered, maximum


def analyze(path):
    raw = path.read_bytes()
    document = json.loads(raw)
    result = {"path": path.as_posix(), "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
              "channels": 0, "keys": 0, "skipped_channels": 0, "redundant_constant_keys": 0,
              "float32_max_error": dict.fromkeys(("rotation", "position", "scale"), 0.0),
              "profiles": {name: {"keys": 0, "max_error": dict.fromkeys(limits, 0.0)} for name, limits in PROFILES.items()}}
    float32 = struct.Struct("<f")
    for animation in document.get("animations", {}).values():
        for bone in animation.get("bones", {}).values():
            for channel in ("rotation", "position", "scale"):
                track = bone.get(channel)
                if track is None:
                    continue
                try:
                    if not isinstance(track, dict):
                        raise ValueError("Not a numeric timestamp map")
                    rows = []
                    for timestamp, vector in track.items():
                        if not isinstance(vector, list) or len(vector) != 3:
                            raise ValueError("Nonlinear or expression channel")
                        values = tuple(float(x) for x in vector)
                        if not all(math.isfinite(x) for x in values):
                            raise ValueError("Nonfinite channel")
                        rows.append((float(timestamp), values))
                    rows.sort()
                except (TypeError, ValueError):
                    result["skipped_channels"] += 1
                    continue
                if not rows:
                    continue
                times, values = zip(*rows)
                if any(b <= a for a, b in zip(times, times[1:])):
                    raise ValueError(f"Non-increasing timestamps: {path}")
                result["channels"] += 1
                result["keys"] += len(rows)
                if all(v == values[0] for v in values):
                    result["redundant_constant_keys"] += max(0, len(rows) - 2)
                f32_error = result["float32_max_error"][channel]
                for vector in values:
                    for value in vector:
                        f32_error = max(f32_error, abs(value - float32.unpack(float32.pack(value))[0]))
                result["float32_max_error"][channel] = f32_error
                for name, tolerances in PROFILES.items():
                    kept, error = simplify(times, values, tolerances[channel])
                    profile = result["profiles"][name]
                    profile["keys"] += len(kept)
                    profile["max_error"][channel] = max(profile["max_error"][channel], error)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path("build/memory/animation-analysis.json"))
    parser.add_argument("--workers", type=int, default=4)
    args = parser.parse_args()
    started = time.perf_counter()
    paths = sorted(Path("src/main/resources/assets/elder_bosses/animations").rglob("*.json"))
    results = []
    with ProcessPoolExecutor(max_workers=max(1, args.workers)) as pool:
        for result in pool.map(analyze, paths, chunksize=1):
            results.append(result)
            if len(results) % 20 == 0:
                print(f"Analyzed {len(results)}/{len(paths)} animation files", flush=True)
    summary = {"files": len(results), "source_bytes": sum(r["bytes"] for r in results),
               "channels": sum(r["channels"] for r in results), "keys": sum(r["keys"] for r in results),
               "skipped_channels": sum(r["skipped_channels"] for r in results),
               "redundant_constant_keys": sum(r["redundant_constant_keys"] for r in results),
               "float32_max_error": {c: max(r["float32_max_error"][c] for r in results) for c in ("rotation", "position", "scale")},
               "profiles": {}, "seconds": time.perf_counter() - started}
    for name, tolerances in PROFILES.items():
        keys = sum(r["profiles"][name]["keys"] for r in results)
        summary["profiles"][name] = {"tolerances": tolerances, "keys": keys,
            "removed_percent": 100 * (1 - keys / summary["keys"]),
            "packed_double_bytes": keys * 32, "packed_float_values_double_time_bytes": keys * 20,
            "max_error": {c: max(r["profiles"][name]["max_error"][c] for r in results) for c in tolerances}}
    summary["baseline_packed_double_bytes"] = summary["keys"] * 32
    summary["baseline_packed_float_values_double_time_bytes"] = summary["keys"] * 20
    report = {"method": "vector RDP with all original key-time residuals checked; first/last keys retained; linear numeric channels only",
              "limits": "Local channel bounds only. No FK/skin/contact or in-game visual validation. Packed byte counts exclude indices/metadata and are not heap measurements.",
              "summary": summary, "files": results}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
