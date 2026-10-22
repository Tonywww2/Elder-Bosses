"""Deterministic original short combat sounds; mono Vorbis for world positioning.

Requires NumPy, SciPy and imageio-ffmpeg (or an FFMPEG executable environment
variable). Generated caches live in build/, final samples in assets/.../sounds/.
"""
from pathlib import Path
import hashlib
import json
import os
import subprocess
import sys
import numpy as np
from scipy.signal import butter, sosfilt

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'build/malenia-audio-tools'))
if os.environ.get('FFMPEG'):
    FFMPEG = os.environ['FFMPEG']
else:
    import imageio_ffmpeg
    FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
RATE = 44100
DEST = ROOT / 'src/main/resources/assets/elder_bosses/sounds/entity/malenia'
DEST.mkdir(parents=True, exist_ok=True)


def air(t, seed, low, high):
    rng = np.random.default_rng(seed)
    noise = sosfilt(butter(2, [low, high], btype='bandpass', fs=RATE, output='sos'), rng.normal(0, 1, len(t)))
    return noise / max(.01, np.std(noise))


def envelope(t, attack, decay):
    return (1 - np.exp(-t / attack)) ** 2 * np.exp(-t / decay)


def sweep(length, seed, heavy=False):
    t = np.arange(int(length * RATE)) / RATE
    env = np.exp(-((t - length * .30) / (length * .19)) ** 2)
    body = air(t, seed, 180 if heavy else 500, 2400 if heavy else 5800)
    shimmer = .09 * np.sin(2 * np.pi * (2100 * t - 1100 * t * t)) * np.exp(-t * 12)
    return body * env * .20 + shimmer


def make(name):
    if name in ('slash', 'heavy_slash', 'thrust'):
        return sweep({'slash': .32, 'heavy_slash': .48, 'thrust': .36}[name], 1810 + len(name), name == 'heavy_slash')
    if name in ('rush', 'wing', 'phantom'):
        length = {'rush': .56, 'wing': .74, 'phantom': .64}[name]
        t = np.arange(int(length * RATE)) / RATE
        signal = air(t, 1940 + len(name), 130, 2200 if name == 'wing' else 4300)
        pulses = np.exp(-((t - .12) / .085) ** 2) + .48 * np.exp(-((t - .31) / .095) ** 2)
        return signal * pulses * .2 + .08 * np.sin(2 * np.pi * (150 * t - 42 * t * t)) * envelope(t, .03, .12)
    if name in ('impact', 'impale'):
        length = .58 if name == 'impact' else .42
        t = np.arange(int(length * RATE)) / RATE
        low = np.sin(2 * np.pi * (100 * t - 48 * t * t)) * envelope(t, .001, .055)
        crunch = air(t, 1751 + len(name), 240, 6500) * envelope(t, .001, .028)
        ring = sum(np.sin(2 * np.pi * f * t) * .022 * np.exp(-t * 16) for f in (770, 1230, 1890))
        return .6 * low + .14 * crunch + (ring if name == 'impale' else 0)
    length = 1.35 if name == 'rot_charge' else 1.85
    t = np.arange(int(length * RATE)) / RATE
    rustle = air(t, 20261018, 120, 2900)
    if name == 'rot_charge':
        env = np.sin(np.pi * np.minimum(1, t / length)) ** .8
        return .18 * rustle * env * (.65 + .35 * np.sin(2 * np.pi * 7 * t) ** 2)
    body = np.sin(2 * np.pi * (76 * t - 11 * t * t)) * envelope(t, .004, .18)
    return .7 * body + .2 * rustle * envelope(t, .004, .36)


def main():
    manifest = []
    for name in ('slash', 'heavy_slash', 'thrust', 'rush', 'wing', 'phantom', 'rot_charge', 'bloom', 'impact', 'impale'):
        samples = make(name)
        # Short edge ramps avoid decoder clicks; preserve natural per-sound dynamics.
        ramp = np.linspace(0, 1, int(RATE * .005))
        samples[:len(ramp)] *= ramp
        samples[-int(RATE * .045):] *= np.linspace(1, 0, int(RATE * .045))
        samples *= .68 / max(.001, np.abs(samples).max())
        path = DEST / (name + '.ogg')
        command = [FFMPEG, '-hide_banner', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1',
                   '-i', 'pipe:0', '-c:a', 'libvorbis', '-q:a', '4', '-metadata', 'artist=Elder Bosses',
                   '-metadata', 'comment=Original deterministic synthesis; no sampled game audio', str(path)]
        subprocess.run(command, input=samples.astype('<f4').tobytes(), check=True, capture_output=True)
        decoded = subprocess.run([FFMPEG, '-v', 'error', '-i', str(path), '-f', 'f32le', '-acodec', 'pcm_f32le', '-'],
                                 check=True, capture_output=True).stdout
        decoded = np.frombuffer(decoded, dtype='<f4')
        peak = float(np.abs(decoded).max())
        assert np.isfinite(decoded).all() and .1 < peak < .99
        manifest.append({'file': path.relative_to(ROOT).as_posix(), 'sha256': hashlib.sha256(path.read_bytes()).hexdigest(),
                         'duration_seconds': len(decoded) / RATE, 'channels': 1, 'sample_rate': RATE, 'peak': peak,
                         'rms': float(np.sqrt(np.mean(decoded ** 2)))})
    output = ROOT / 'tools/malenia-source/audio/skill_audio.json'
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps({'source': 'Original deterministic procedural synthesis', 'sounds': manifest}, indent=2) + '\n', encoding='utf-8')
    print(f'Encoded and decoded {len(manifest)} mono Vorbis effects; finite samples, no clipping.')


if __name__ == '__main__':
    main()
