"""Sample an expanded, user-supplied HKX skeleton and its animation packages.

Input frames are fractional 30 Hz event frames. Results use the source axes and
units, with all local bone motion and without the separate extractedMotion.
"""
from pathlib import Path
import math
import os
import re
import sys

import numpy as np
from scipy.interpolate import BSpline
from scipy.spatial.transform import Rotation


def _normalize(q):
    norm = np.linalg.norm(q, axis=-1, keepdims=True)
    if not np.isfinite(norm).all() or np.any(norm < 1e-10):
        raise ValueError("Invalid source quaternion")
    return q / norm


def _curve(header, values, samples):
    if header is None:
        return values
    # Each HKX spline carries its own degree and knots. Evaluate all native
    # keys together, including both sides of a shared block boundary.
    if len(header.knots) != len(values) + header.degree + 1:
        raise ValueError("Incomplete spline control points")
    return BSpline(header.knots, values, header.degree, extrapolate=False)(samples)


def _vector(track, samples, output):
    for i, axis in enumerate("xyz"):
        values = getattr(track, axis)
        output[:, i] = values if np.isscalar(values) else _curve(track.spline_header, values, samples)


def _pose(data, keys, parents):
    """Interpolate local T/R/S first. Keep affine position and rigid axes separate."""
    lo = np.floor(keys).astype(int)
    hi = np.minimum(lo + 1, len(data) - 1)
    f = (keys - lo)[:, None, None]
    a, b = data[lo], data[hi]
    p = a[:, :, :3] * (1 - f) + b[:, :, :3] * f
    scale = a[:, :, 7:] * (1 - f) + b[:, :, 7:] * f
    qa, qb = a[:, :, 3:7], b[:, :, 3:7]
    dot = np.sum(qa * qb, axis=-1, keepdims=True)
    qb = np.where(dot < 0, -qb, qb)
    # Shortest-arc SLERP with a well-defined limit for coincident rotations.
    angle = np.arccos(np.minimum(1, np.abs(dot))) / np.pi
    q = ((1 - f) * np.sinc((1 - f) * angle) * qa + f * np.sinc(f * angle) * qb) / np.sinc(angle)
    r = Rotation.from_quat(q.reshape(-1, 4)).as_matrix().reshape(*q.shape[:2], 3, 3)
    affine = r * scale[:, :, None, :]
    for i, parent in enumerate(parents):
        if parent < 0:
            continue
        p[:, i] = p[:, parent] + np.einsum("nij,nj->ni", affine[:, parent], p[:, i])
        affine[:, i] = affine[:, parent] @ affine[:, i]
        r[:, i] = r[:, parent] @ r[:, i]
    if not np.isfinite(p).all() or not np.isfinite(r).all():
        raise ValueError("Non-finite animated transform")
    return p, r


class SourceSkeleton:
    def __init__(self, folder: Path):
        tools = Path(__file__).resolve().parents[2] / ".workspace-tools"
        os.environ["USERPROFILE"] = str(tools)
        sys.path.insert(0, str(tools / "python"))
        from soulstruct.havok.fromsoft.eldenring import SkeletonHKX

        skeletons = list(folder.glob("*.anibnd/skeleton.hkx"))
        if len(skeletons) != 1:
            raise ValueError(f"Expected one expanded skeleton in {folder}")
        s = SkeletonHKX.from_path(skeletons[0]).skeleton.skeleton
        self.names = [b.name for b in s.bones]
        self._index = {name: i for i, name in enumerate(self.names)}
        self._parents = list(map(int, s.parentIndices))
        n = len(self.names)
        if not n or len(self._index) != n or len(s.referencePose) != n or len(self._parents) != n:
            raise ValueError("Incomplete or ambiguous skeleton")
        if any(parent < -1 or parent >= i for i, parent in enumerate(self._parents)):
            raise ValueError("Expected parent-first skeleton")
        self._bind = np.array([[getattr(v, a) for v, axes in (
            (t.translation, "xyz"), (t.rotation, "xyzw"), (t.scale, "xyz")) for a in axes]
            for t in s.referencePose], dtype=np.float64)
        if not np.isfinite(self._bind).all():
            raise ValueError("Non-finite reference transform")
        self._bind[:, 3:7] = _normalize(self._bind[:, 3:7])
        self.clips: dict[int, Path] = {}
        self._packages = {}
        self._compendia = {}
        self._cached = None
        self._duration = 0.
        self._data = None
        for path in sorted(folder.glob("*.anibnd/a*_*.hkx")):
            match = re.fullmatch(r"a(\d+)_(\d{6})", path.stem)
            if not match:
                continue
            group, number = map(int, match.groups())
            clip = group * 1_000_000 + number
            if clip in self.clips:
                raise ValueError(f"Duplicate animation {clip}")
            if path.parent not in self._packages:
                packages = list(path.parent.glob("*.compendium"))
                if len(packages) != 1:
                    raise ValueError(f"Expected one compendium in {path.parent}")
                self._packages[path.parent] = packages[0]
            self.clips[clip] = path
        if not self.clips:
            raise ValueError(f"No animations in {folder}")

    def _load(self, clip_id):
        if self._cached == clip_id:
            return
        from soulstruct.havok import HKX
        from soulstruct.havok.fromsoft.eldenring import AnimationHKX

        path = self.clips[clip_id]
        package = self._packages[path.parent]
        if package not in self._compendia:
            self._compendia[package] = HKX.from_path(package)
        container = AnimationHKX.from_path(path, compendium=self._compendia[package]).animation_container
        container.load_spline_data()
        a = container.hkx_animation
        count = int(container.frame_count)
        step = int(a.maxFramesPerBlock) - 1
        blocks = container.spline_data.blocks
        tracks = list(map(int, container.get_track_bone_indices()))
        if (count < 2 or step < 1 or len(blocks) != math.ceil((count - 1) / step)
                or not math.isfinite(a.duration) or a.duration <= 0 or a.frameDuration <= 0
                or not math.isclose(a.blockDuration, step * a.frameDuration, rel_tol=1e-5)
                or not math.isclose(a.duration, (count - 1) * a.frameDuration, rel_tol=1e-5)):
            raise ValueError(f"Invalid spline block clock in {path.name}")
        if (not tracks or len(set(tracks)) != len(tracks) or len(tracks) != container.track_count
                or min(tracks) < 0 or max(tracks) >= len(self.names)
                or any(len(block) != len(tracks) for block in blocks)):
            raise ValueError(f"Invalid bone mapping in {path.name}")
        data = np.tile(self._bind, (count, 1, 1))
        for i, block in enumerate(blocks):
            start = i * step
            # Overwrite the shared endpoint with the next block's first frame.
            portion = data[start:start + step + 1]
            samples = np.arange(len(portion), dtype=np.float64)
            for bone, track in zip(tracks, block):
                row = portion[:, bone]
                _vector(track.translation, samples, row[:, :3])
                _vector(track.scale, samples, row[:, 7:])
                rot = track.rotation
                if rot.spline_header is None:
                    row[:, 3:7] = rot.value.data
                else:
                    row[:, 3:7] = _curve(rot.spline_header, [q.data for q in rot.value], samples)
        if not np.isfinite(data).all():
            raise ValueError(f"Missing or non-finite transform in {path.name}")
        data[:, :, 3:7] = _normalize(data[:, :, 3:7])
        self._cached, self._duration, self._data = clip_id, float(a.duration) * 30, data

    def sample(self, clip_id: int, frames: np.ndarray, names: list[str]) -> tuple[np.ndarray, np.ndarray]:
        """Return world positions (frames, bones, 3) and rotations (frames, bones, 3, 3)."""
        frames = np.asarray(frames, dtype=np.float64)
        if frames.ndim != 1 or not np.isfinite(frames).all():
            raise ValueError("Expected a finite one-dimensional frame array")
        indices = [self._index[name] for name in names]
        self._load(clip_id)
        if np.any(frames < -1e-4) or np.any(frames > self._duration + 1e-4):
            raise ValueError(f"Clip {clip_id} lies within [0, {self._duration:.6f}] at 30 Hz")
        if not len(frames) or not indices:
            return np.empty((len(frames), len(indices), 3)), np.empty((len(frames), len(indices), 3, 3))
        keys = np.clip(frames / self._duration, 0, 1) * (len(self._data) - 1)
        p, r = _pose(self._data, keys, self._parents)
        return p[:, indices], r[:, indices]
