"""Back up, conservatively reduce, or restore the current runtime animations.

Run from any directory. Only linear numeric TRS channels are supported. JSON has
no float type: XYZ values use float32 round-trip decimals; timestamps retain their
original text. GeckoLib still controls its own internal numeric representation.
"""

import argparse
from concurrent.futures import ProcessPoolExecutor
from datetime import datetime, timezone
from decimal import Decimal
import hashlib
import json
import math
from pathlib import Path
import struct
from zipfile import ZIP_DEFLATED, ZipFile

from analyze_animation_memory import PROFILES, simplify

ROOT = Path(__file__).resolve().parents[2]
ANIMATIONS = ROOT / "src/main/resources/assets/elder_bosses/animations"
ASSET_MANIFEST = ROOT / "tools/malenia-source/current_assets.json"
LIMITS = PROFILES["conservative"]
F32 = struct.Struct("<f")


def sha(data):
    return hashlib.sha256(data).hexdigest()


def save_json(path, document):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(document, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def target(relative):
    path = (ROOT / relative).resolve()
    if not path.is_relative_to(ROOT) or path == ROOT:
        raise ValueError(f"Path outside workspace: {relative}")
    return path


def backup():
    identity = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S.%fZ")
    folder = ROOT / "backups/animations" / identity
    folder.mkdir(parents=True, exist_ok=False)
    paths = sorted(p for p in ANIMATIONS.rglob("*") if p.is_file()) + [ASSET_MANIFEST]
    manifest = {"created_utc": identity, "archive": "animations-original.zip",
                "purpose": "Exact current workspace animations before conservative float32 reduction",
                "animation_files": len(paths) - 1, "files": []}
    with ZipFile(folder / manifest["archive"], "x", ZIP_DEFLATED, compresslevel=6) as archive:
        for path in paths:
            raw = path.read_bytes()
            relative = path.relative_to(ROOT).as_posix()
            archive.writestr(relative, raw)
            manifest["files"].append({"path": relative, "bytes": len(raw), "sha256": sha(raw)})
        archive.writestr("backup-manifest.json", json.dumps(manifest, indent=2) + "\n")
    save_json(folder / "manifest.json", manifest)
    with ZipFile(folder / manifest["archive"]) as archive:
        for row in manifest["files"]:
            if sha(archive.read(row["path"])) != row["sha256"] or sha(target(row["path"]).read_bytes()) != row["sha256"]:
                raise ValueError(f"Backup verification failed: {row['path']}")
    archive_hash = sha((folder / manifest["archive"]).read_bytes())
    (folder / "animations-original.zip.sha256").write_text(archive_hash + "  animations-original.zip\n", encoding="ascii")
    print(f"Verified backup of {manifest['animation_files']} animation files: {folder.relative_to(ROOT).as_posix()}", flush=True)
    return folder


def open_backup(folder):
    folder = folder.resolve()
    if not folder.is_relative_to(ROOT / "backups/animations"):
        raise ValueError("Use a backup inside this workspace's backups/animations directory")
    manifest = json.loads((folder / "manifest.json").read_text(encoding="utf-8"))
    archive_path = folder / "animations-original.zip"
    expected = (folder / "animations-original.zip.sha256").read_text().split()[0]
    if sha(archive_path.read_bytes()) != expected:
        raise ValueError("Backup archive checksum differs")
    with ZipFile(archive_path) as archive:
        if json.loads(archive.read("backup-manifest.json")) != manifest:
            raise ValueError("External and archived manifests differ")
        for row in manifest["files"]:
            path = target(row["path"])
            if not (path.is_relative_to(ANIMATIONS) or path == ASSET_MANIFEST):
                raise ValueError(f"Not an animation backup target: {path}")
            raw = archive.read(row["path"])
            if sha(raw) != row["sha256"] or len(raw) != row["bytes"]:
                raise ValueError(f"Corrupt backup member: {row['path']}")
    return manifest, archive_path


def float_literal(value):
    """Nine significant digits round-trip to the same IEEE754 binary32 value."""
    quantized = F32.unpack(F32.pack(float(value)))[0]
    if not math.isfinite(quantized):
        raise ValueError("Nonfinite or overflowing float32 value")
    if quantized == 0:
        return -0.0 if math.copysign(1.0, quantized) < 0 else 0
    text = format(quantized, ".9g")
    # Blockbench stringifies tiny JSON numbers into scientific-notation Molang.
    if abs(quantized) < 1e-6:
        return format(Decimal(text), "f")
    number = float(text)
    return int(number) if number.is_integer() else number


def rows(track):
    if not isinstance(track, dict) or not track:
        raise ValueError("Expected a nonempty linear numeric timestamp map")
    result = []
    for timestamp, vector in track.items():
        if not isinstance(vector, list) or len(vector) != 3:
            raise ValueError("Nonlinear channels and expressions must not be reduced")
        time = float(timestamp)
        values = tuple(float(v) for v in vector)
        if not math.isfinite(time) or not all(math.isfinite(v) for v in values):
            raise ValueError("Nonfinite time or vector")
        result.append((time, timestamp, values))
    result.sort()
    if any(b[0] <= a[0] for a, b in zip(result, result[1:])):
        raise ValueError("Duplicate numeric timestamps")
    return result


def reduce_track(track, tolerance):
    original = rows(track)
    times = [r[0] for r in original]
    values = [r[2] for r in original]
    literals = [tuple(float_literal(v) for v in vector) for vector in values]
    quantized = [tuple(float(v) for v in vector) for vector in literals]
    if any(abs(a - b) > tolerance for v, q in zip(values, quantized) for a, b in zip(v, q)):
        raise ValueError("float32 alone exceeds this channel's error budget")
    kept, _ = simplify(times, values, tolerance)
    keep = set(kept)
    pending = list(zip(kept, kept[1:]))
    # Refine against serialized float32 endpoints so quantization is included in
    # the conservative budget, rather than adding it on top of the RDP error.
    while pending:
        first, last = pending.pop()
        if last <= first + 1:
            continue
        a, b = quantized[first], quantized[last]
        worst, split = tolerance, -1
        for i in range(first + 1, last):
            p = (times[i] - times[first]) / (times[last] - times[first])
            error = max(abs(values[i][c] - (a[c] + (b[c] - a[c]) * p)) for c in range(3))
            if error > worst:
                worst, split = error, i
        if split >= 0:
            keep.add(split)
            pending.extend(((first, split), (split, last)))
    return {original[i][1]: list(literals[i]) for i in sorted(keep)}


def metadata(document):
    """Everything except numeric TRS values, including bone/channel names."""
    result = {k: v for k, v in document.items() if k != "animations"}
    result["animations"] = {}
    for name, animation in document["animations"].items():
        item = {k: v for k, v in animation.items() if k != "bones"}
        item["bones"] = {}
        for bone, channels in animation["bones"].items():
            item["bones"][bone] = {k: ("numeric_TRS" if k in LIMITS else v) for k, v in channels.items()}
        result["animations"][name] = item
    return result


def verify(original, candidate):
    if metadata(original) != metadata(candidate):
        raise ValueError("Animation names, bones, timing, events or other metadata changed")
    before = after = channels = 0
    maximum = dict.fromkeys(LIMITS, 0.0)
    for name, animation in original["animations"].items():
        for bone, tracks in animation["bones"].items():
            for channel, track in tracks.items():
                if channel not in LIMITS:
                    continue
                reduced = candidate["animations"][name]["bones"][bone][channel]
                old, new = rows(track), rows(reduced)
                if old[0][1] != new[0][1] or old[-1][1] != new[-1][1]:
                    raise ValueError("Channel endpoint timestamp changed")
                for _, timestamp, vector in new:
                    if timestamp not in track:
                        raise ValueError("New/rounded timestamp")
                    for axis, value in enumerate(vector):
                        if F32.pack(value) != F32.pack(float(track[timestamp][axis])):
                            raise ValueError(f"Value does not round-trip to original float32: {name}/{bone}/{channel}/{timestamp}/{axis}")
                        literal = reduced[timestamp][axis]
                        if value != 0 and abs(value) < 1e-6 and (not isinstance(literal, str) or "e" in literal.lower()):
                            raise ValueError("Unsafe tiny Molang literal")
                index = 0
                for time, _, vector in old:
                    while index + 1 < len(new) and new[index + 1][0] < time:
                        index += 1
                    left, right = new[index], new[min(index + 1, len(new) - 1)]
                    p = 0.0 if left[0] == right[0] else (time - left[0]) / (right[0] - left[0])
                    error = max(abs(vector[c] - (left[2][c] + (right[2][c] - left[2][c]) * p)) for c in range(3))
                    maximum[channel] = max(maximum[channel], error)
                    if error > LIMITS[channel] + 1e-10:
                        raise ValueError(f"Combined {channel} error exceeds conservative bound: {error}")
                before += len(old)
                after += len(new)
                channels += 1
    return {"keys_before": before, "keys_after": after, "channels": channels, "max_error": maximum}


def prepare_file(job):
    archive_path, row, staging = job
    with ZipFile(archive_path) as archive:
        raw = archive.read(row["path"])
    original = json.loads(raw)
    candidate = json.loads(raw)
    for animation in candidate["animations"].values():
        for tracks in animation["bones"].values():
            for channel in LIMITS:
                if channel in tracks:
                    tracks[channel] = reduce_track(tracks[channel], LIMITS[channel])
    output = (json.dumps(candidate, ensure_ascii=False, separators=(",", ":"), allow_nan=False) + "\n").encode("utf-8")
    # Validate what will actually be loaded, not an unencoded in-memory candidate.
    result = verify(original, json.loads(output))
    path = staging / row["path"]
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(output)
    return {"path": row["path"], "original_sha256": row["sha256"], "sha256": sha(output),
            "bytes_before": len(raw), "bytes_after": len(output), **result}


def apply(folder, workers):
    manifest, archive = open_backup(folder)
    for row in manifest["files"]:
        if sha(target(row["path"]).read_bytes()) != row["sha256"]:
            raise ValueError(f"Workspace differs from backup; refusing cumulative reduction: {row['path']}")
    animation_rows = [r for r in manifest["files"] if target(r["path"]).is_relative_to(ANIMATIONS)]
    current_paths = {p.relative_to(ROOT).as_posix() for p in ANIMATIONS.rglob("*") if p.is_file()}
    if current_paths != {r["path"] for r in animation_rows}:
        raise ValueError("Animation file inventory changed after backup")
    staging = ROOT / "build/animation-compression" / folder.name
    files = []
    with ProcessPoolExecutor(max_workers=max(1, workers)) as pool:
        for result in pool.map(prepare_file, ((archive, r, staging) for r in animation_rows)):
            files.append(result)
            if len(files) % 20 == 0:
                print(f"Prepared and verified {len(files)}/{len(animation_rows)} animations", flush=True)
    assets = json.loads(ASSET_MANIFEST.read_text(encoding="utf-8"))
    hashes = {r["path"]: r["sha256"] for r in files}
    for row in assets["files"]:
        if row["runtime"] in hashes:
            row["sha256"] = hashes[row["runtime"]]
    # All candidates have passed before the first production resource is replaced.
    for row in manifest["files"]:
        if sha(target(row["path"]).read_bytes()) != row["sha256"]:
            raise ValueError(f"Workspace changed during preparation: {row['path']}")
    for row in files:
        (staging / row["path"]).replace(target(row["path"]))
    ASSET_MANIFEST.write_text(json.dumps(assets, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    for row in files:
        if sha(target(row["path"]).read_bytes()) != row["sha256"]:
            raise ValueError(f"Applied animation checksum differs: {row['path']}")
    summary = {"files": len(files), "channels": sum(r["channels"] for r in files),
               "keys_before": sum(r["keys_before"] for r in files), "keys_after": sum(r["keys_after"] for r in files),
               "bytes_before": sum(r["bytes_before"] for r in files), "bytes_after": sum(r["bytes_after"] for r in files),
               "max_error": {c: max(r["max_error"][c] for r in files) for c in LIMITS}}
    summary["removed_key_percent"] = 100 * (1 - summary["keys_after"] / summary["keys_before"])
    report = {"status": "applied", "backup": folder.relative_to(ROOT).as_posix(),
              "profile": "conservative", "combined_error_limits": LIMITS,
              "numeric_policy": "XYZ float32 round-trip decimals; original double-precision timestamp strings; tiny decimal Molang literals retained",
              "limits": "Bounds cover local linear curves, including serialization/float32. No all-time FK/skin/contact or in-game visual guarantee. JSON/GeckoLib do not guarantee float32 heap storage.",
              "summary": summary, "files": files}
    save_json(folder / "compression-report.json", report)
    print(json.dumps(summary, indent=2), flush=True)
    print(f"Applied animations. Report: {(folder / 'compression-report.json').relative_to(ROOT).as_posix()}", flush=True)


def restore(folder):
    manifest, archive_path = open_backup(folder)
    # Every archive member and target is validated before restoring any file.
    with ZipFile(archive_path) as archive:
        for row in manifest["files"]:
            path = target(row["path"])
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(archive.read(row["path"]))
    for row in manifest["files"]:
        if sha(target(row["path"]).read_bytes()) != row["sha256"]:
            raise ValueError(f"Restored checksum differs: {row['path']}")
    save_json(folder / "restore-receipt.json", {"restored_utc": datetime.now(timezone.utc).isoformat(), "files": len(manifest["files"]), "exact_checksums_verified": True})
    print(f"Restored {manifest['animation_files']} exact animation files and the asset manifest. Rebuild the mod JAR to use the restored version.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--backup", action="store_true", help="Create and verify an exact durable backup only")
    mode.add_argument("--apply", type=Path, metavar="BACKUP_DIRECTORY", help="Apply conservative reduction to an unchanged verified backup")
    mode.add_argument("--restore", type=Path, metavar="BACKUP_DIRECTORY", help="Restore backed-up files byte for byte")
    parser.add_argument("--workers", type=int, default=4)
    args = parser.parse_args()
    if args.backup:
        backup()
    elif args.apply:
        apply(target(args.apply), args.workers)
    else:
        restore(target(args.restore))


if __name__ == "__main__":
    main()
