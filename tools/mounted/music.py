"""Write the two original, sample-free Putrescent Knight battle loops.

Run with Python 3.13, numpy, scipy and FFmpeg (libvorbis, ebur128). Set FFMPEG
to the executable if needed. Times in the score are eighth notes in 6/8.
"""
from functools import lru_cache
from pathlib import Path
import math
import os
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / ".workspace-tools/python"), str(ROOT / "build/python-tools")]
import numpy as np
from scipy import fft, signal

RATE = 32_000
SAMPLES = 48 * RATE
TAU = 2 * math.pi
OUTPUT = ROOT / "src/main/resources/assets/elder_bosses/sounds/music/putrescent_knight"


def find_codec():
    path = os.getenv("FFMPEG") or shutil.which("ffmpeg")
    if path:
        return path
    try:
        import imageio_ffmpeg
        return imageio_ffmpeg.get_ffmpeg_exe()
    except ImportError:
        local = Path(os.getenv("APPDATA", "")) / "bilibili/ffmpeg/ffmpeg.exe"
        if local.is_file():
            return str(local)
        raise RuntimeError("Please set FFMPEG to an FFmpeg executable with libvorbis")


FFMPEG = find_codec()


def pcm(*args, data=None):
    result = subprocess.run([FFMPEG, "-hide_banner", "-nostdin", *args], input=data,
                            capture_output=True)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors="replace")[-1600:])
    return result


def seconds(length):
    return np.arange(round(RATE * length)) / RATE


def freq(note):
    return 440 * 2 ** ((note - 69) / 12)


def shape(t, start, end):
    return np.sin(np.clip(t / start, 0, 1) * math.pi/2) ** 2 * (
        np.sin(np.clip((t[-1]-t) / end, 0, 1) * math.pi/2) ** 2)


def band(rng, n, lo, hi):
    x = signal.sosfilt(signal.butter(2, (lo, hi), fs=RATE, btype="band", output="sos"),
                       rng.standard_normal(n))
    return x / np.std(x)


# Bowed voices share a resonant body but have separate partial phases, pitch
# drifts, pressure and vibrato. Vowels use a more steeply rolled-off source.
@lru_cache(None)
def spectrum(note, color, player):
    f = freq(note)
    k = np.arange(1, min(85, int(8600 / f) + 1))
    hz = k * f

    def resonance(center, width):
        return np.exp(-0.5 * ((hz - center) / width) ** 2)

    if color == "choir":
        amp = (0.25 + 2.2*resonance(505, 100) + 1.8*resonance(905, 130)
               + 0.65*resonance(2400, 230)) / k**1.35
    else:
        amp = (0.68 + 0.7*resonance(270, 85) + 0.68*resonance(490, 100)
               + 0.59*resonance(1050, 190) + 1.24*resonance(2350, 530)) / k**1.02
        cutoff = {"bass": 1150, "bow": 3300, "lead": 3950, "pulse": 2350}[color]
        amp *= np.exp(-(hz / cutoff)**2)
    rng = np.random.default_rng(38_000 + 23*note + player)
    coeff = amp * rng.uniform(0.8, 1.2, len(k)) * np.exp(1j * rng.normal(0, 0.8, len(k)))
    table = fft.irfft(np.r_[0, coeff], n=8192)
    return table / np.std(table)


class Score:
    def __init__(self, second):
        self.rng = np.random.default_rng(9315 + second)
        self.second = second
        self.step = 0.25 if second else 1/3
        self.dry = np.zeros((2, SAMPLES))
        self.send = np.zeros_like(self.dry)

    def put(self, at, x, level, pan, wet):
        """Wrap notes and releases across the loop boundary before processing."""
        p = round(at * self.step * RATE) % SAMPLES
        n = min(len(x), SAMPLES - p)
        a = (pan + 1) * math.pi/4
        for i, gain in enumerate((math.cos(a), math.sin(a))):
            data = x * level * gain
            for bus, scale in ((self.dry[i], 1), (self.send[i], wet)):
                bus[p:p+n] += scale * data[:n]
                if n < len(data):
                    bus[:len(data)-n] += scale * data[n:]

    def bow(self, at, note, length, level, color="bow", pan=0):
        rng = self.rng
        attack, release, vibrato, voices, wet = {
            "bass": (.12, .24, .001, 2, .16), "pulse": (.024, .11, .0014, 2, .28),
            "bow": (.23, .38, .0029, 3, .55), "lead": (.092, .19, .0049, 4, .47),
            "choir": (.46, .58, .0035, 5, .95)
        }[color]
        duration = length*self.step
        attack = min(attack, .43*duration)
        t = seconds(duration + release)
        env = shape(t, attack, release + duration*.12)
        if color == "pulse":
            env *= .35 + .91*np.exp(-t*7.7)
        else:
            env *= .85 + .21*np.sin(t * math.pi / duration - .55)
        for i in range(voices):
            phase = rng.uniform(0, TAU)
            jitter = rng.uniform(-1, 1)
            detune = (i/(voices-1)-.5) * (.0017 if color == "bass" else .006) + .0005*jitter
            pitch = (1 + detune + .0008*np.sin(6.2*t + phase)
                     + vibrato*np.minimum(1, t*4)*np.sin(TAU*(5.25+.52*jitter)*t + phase)
                     - .009*np.exp(-t*26))
            u = (np.cumsum(pitch) * (freq(note)/RATE) + phase)*8192
            table = spectrum(note, color, i)
            index = u.astype(np.int32)
            a = table[index & 8191]
            voice = a + (u-index)*(table[(index+1) & 8191]-a)
            voice *= 1 + .095*np.sin(8.5*t + phase)
            width = .085 if color == "bass" else .52
            self.put(at + rng.uniform(-.025, .025), voice*env, level/math.sqrt(voices),
                     pan + width * (i/(voices-1)-.5), wet)
        if color != "bass":
            grain = band(rng, len(t), 1060, 4050)
            self.put(at, grain*env*(.017 + .084*np.exp(-t*18)), level, pan, wet)

    def glass(self, at, note, level, pan):
        t = seconds(3.6)
        x = np.zeros_like(t)
        for ratio, strength, decay in ((1, 1, 1.45), (1.003, .51, 1.8), (2.01, .32, 2.2),
                                       (2.72, .17, 3.1), (4.16, .11, 4.3), (5.81, .08, 6.7)):
            x += np.sin(TAU*freq(note)*ratio*t) * strength*np.exp(-t*decay)
        self.put(at, x*shape(t, .012, .27), level, pan, 1.04)

    def strike(self, at, level, hoof=False, pan=0):
        rng = self.rng
        t = seconds(.26 if hoof else 1.65)
        f = (185 if hoof else 54) * rng.uniform(.87, 1.09)
        drop = .005 if hoof else .032
        phase = TAU * f * (t + drop*.68*(1 - np.exp(-t/drop)))
        decay = 29 if hoof else 4.8
        shell = np.zeros_like(t)
        for partial, volume in ((1, 1), (1.54, .64), (2.18, .53), (2.68, .33), (3.38, .22)):
            shell += volume*np.sin(phase*partial) * np.exp(-decay*t*partial**.72)
        impact = band(rng, len(t), 660 if hoof else 95, 2900 if hoof else 950)
        x = (shell + .56 * impact * np.exp(-decay*3*t)) * shape(t, .0016, .035)
        if hoof:
            x += .46 * np.roll(x, round(rng.uniform(.021,.041)*RATE))
        self.put(at + rng.uniform(-.018,.018), x, level, pan, .43 if hoof else .24)

    def wash(self, downbeat, level):
        # Inhale and splash, with a low bronze after-ring.
        t = seconds(4.5)
        offset = t - 2.5
        env = np.exp(np.where(offset < 0, 1.9*offset, -3.1*offset)) * shape(t, .5, .4)
        for side in (-1, 1):
            x = band(self.rng, len(t), 440, 4600)
            for n in (62, 69, 74, 86):
                x += .38*np.sin(TAU*freq(n)*(1+.0015*side)*t)
            self.put(downbeat - 2.5/self.step, x*env, level, .79*side, .91)

    def space(self):
        # Circular convolution carries the previous cycle's reflections into
        # the first bar. Use slightly different early returns at each ear.
        send = fft.rfft(self.send)
        t = seconds(3.65)
        for i in (0, 1):
            ir = band(self.rng, len(t), 155, 4650) * np.exp(-2.07*t)*shape(t, .10, .25)
            ir[:round(.034*RATE)] = 0
            ir *= .77 / np.linalg.norm(ir)
            for delay, amount in ((.038,.26),(.069,-.16),(.113,.13),(.182,.12),(.265,-.09)):
                ir[round((delay+self.rng.uniform(-.008,.008))*RATE)] += amount
            self.dry[i] += fft.irfft((.83*send[i]+.45*send[1-i])*fft.rfft(ir, SAMPLES))
        # Smooth subsonic buildup without introducing a filter startup transient.
        hz = fft.rfftfreq(SAMPLES, 1/RATE)
        curve = (1/np.sqrt(1+(29/np.maximum(hz, .01))**8)
                 * (1 - .17*np.exp(-.5*((hz-315)/110)**2)))
        x = fft.irfft(fft.rfft(self.dry)*curve)
        x *= .125 / np.sqrt(np.mean(x*x))
        return (.82*np.tanh(x/.82)).T.copy()


# Chord voicings are deliberately spread above the bass. Lower-case n is
# D minor over C, s suspends the leading tone until the next bar.
HARMONY = {
    "d": (38, 50, 57, 65), "n": (36, 50, 57, 65), "b": (34, 53, 58, 62),
    "e": (39, 51, 58, 67), "g": (43, 50, 58, 67), "s": (33, 52, 57, 62),
    "a": (33, 52, 57, 61), "c": (36, 48, 55, 64), "f": (41, 53, 57, 60),
}

# Lost Procession. The falling minor second from Eb to D keeps returning.
# Each sequence contains pairs of MIDI note and duration, 0 denotes a rest.
PROCESSION = [
    (0,4.5, 57,1.5), (62,2.5, 63,.5, 65,1, 62,2),
    (58,3.5, 53,2.5), (55,2, 58,1, 63,3),
    (62,4.5, 0,1.5), (55,1.5, 58,1.5, 62,2, 60,1),
    (57,2, 64,1, 62,3), (61,4, 57,2),
    (65,1.5, 70,2.5, 69,1, 65,1), (65,1.5, 69,1.5, 72,2, 69,1),
    (67,3, 64,1.5, 60,1.5), (63,1.5, 70,1.5, 67,3),
    (65,3, 62,2, 58,1), (55,1, 62,2, 67,2, 65,1),
    (64,1, 62,3.5, 57,1.5), (61,3, 64,1, 57,1, 0,1),
    (62,4.5, 57,1.5), (60,1, 62,1, 65,1.5, 69,1.5, 72,1),
    (70,2, 67,1, 65,1.5, 63,1.5), (62,3, 58,2, 53,1),
    (55,1.5, 57,.5, 58,1, 62,3), (63,1.5, 65,.5, 67,2, 58,2),
    (57,1.5, 62,4.5), (64,1, 61,3, 0,2),
]

# White Current. The first eight bars recall the procession an octave up.
CURRENT = [
    (69,1.5, 74,2, 75,.5, 74,2), (72,1, 69,2, 65,1, 69,2),
    (70,3, 65,1, 70,1, 74,1), (75,2, 74,1, 70,1, 67,2),
    (67,1, 70,1, 74,2.5, 72,1.5), (69,2, 65,1, 62,3),
    (64,1.5, 69,1.5, 74,3), (73,2, 76,1, 73,2, 69,1),
    (77,4, 74,1, 70,1), (69,1.5, 72,1.5, 77,2, 76,1),
    (76,2, 72,1, 67,3), (75,1.5, 74,.5, 70,1, 67,2, 63,1),
    (65,2, 70,2, 69,1, 65,1), (67,1, 70,2, 74,2, 77,1),
    (76,1.5, 74,3, 69,1.5), (73,4, 0,2),
    (0,2, 57,1, 62,3), (63,1, 62,2, 57,1, 53,2),
    (53,1, 58,2, 62,3), (63,3, 67,2, 70,1),
    (70,1, 67,2, 62,1, 58,2), (60,1.5, 65,1.5, 69,2, 72,1),
    (70,2, 75,2, 74,1, 70,1), (69,2, 74,2, 76,2),
    (77,3, 74,1, 70,2), (69,1.5, 72,1.5, 77,3),
    (79,2, 77,1, 75,1.5, 74,1.5), (74,3, 69,1, 65,2),
    (67,1, 70,1, 74,2, 77,2), (75,1.5, 74,.5, 70,1, 67,2, 63,1),
    (62,2, 65,1, 69,2, 74,1), (73,3, 69,1, 0,2),
]

def compose(second):
    score = Score(second)
    chords = ("dnbegdsa" "bfcebgsa" "ddbegnes" "bfedgeda" if second
              else "ddbedgsa" "bfcebgsa" "dnebgeda")
    melody = CURRENT if second else PROCESSION
    contour = ([.90, .97, 1, 1.05, .72, .91, 1.08, 1.02] if second
               else [.64, .79, .91, 1, .78, .85])
    for bar, (symbol, line) in enumerate(zip(chords, melody, strict=True)):
        pos = 6*bar
        root, low, mid, high = HARMONY[symbol]
        gain = contour[bar//4]
        quiet = 16 <= bar < 20 if second else bar < 4
        if bar % 8 == 0:
            score.wash(pos, .094 if second else .058)
        # Leave one or two beats between successive bass bows. A brief
        # rising figure in the cellos answers the high phrase in phase two.
        if (second or bar % 4 != 1) and not (second and bar in (16, 17)):
            score.bow(pos, root, (4.45 if second else 3.45), .34*gain, "bass")
        score.bow(pos, low, 5.35, .133*gain, "bow", -.31)
        score.bow(pos+.2, mid, 5.58, .155*gain, "choir", .26)
        if not quiet:
            score.bow(pos-.15, high, 5.6, .115*gain, "choir", -.12)
        if second and (bar in range(7, 16) or bar >= 22):
            score.bow(pos+.08, mid+12, 5.44, .095*gain, "bow", .39)
        cursor = 0
        for k, (note, length) in enumerate(zip(line[::2], line[1::2])):
            if note:
                vel = gain * (1 if k == 0 or cursor == 3 else .85)
                lead = .213 if note >= 70 else .254
                score.bow(pos+cursor, note, length*.95, lead*vel, "lead", -.11)
                if second and note >= 70 and length >= 1.5 and bar % 4 < 3:
                    score.bow(pos+cursor+.08, note-12, length*.86, .105*vel, "lead", .27)
            cursor += length
        assert cursor == 6
        if second:
            pulse = ((0, root+12), (1, mid), (2.5, low), (3, root+12), (4, low), (5, mid))
            if bar % 2:
                pulse = ((0, low), (1.5, mid), (2, high), (3.5, low), (5, root+12))
        else:
            pulse = ((0, low), (2, mid), (3.5, low)) if bar % 2 else ((1, low), (3, mid), (4, low))
        for beat, note in pulse:
            if (quiet and beat > 2) or (bar%8 == 7 and beat > 3):
                continue
            weight = 1.32 if beat in (0,3) else .82
            score.bow(pos+beat, note, .62 if second else .83, .185*weight*gain, "pulse", .27)
        # Only the late sections get the high glass answer.
        if second:
            notes = (mid+24, high+12, low+24)
            for j, beat in enumerate((0, 2, 4.5) if bar % 2 == 0 else (1.5, 3)):
                if not quiet or j == 0:
                    score.glass(pos+beat, notes[j], (.135 if j == 0 else .091)*gain, (-1)**j*.53)
        elif bar % 4 == 2 or bar == 17:
            score.glass(pos+3.5, mid+24, .058, .57)
        # The double steps lean into the next downbeat. Drum fills break
        # the pattern before each of the three cadences.
        accents = [(0, 1.18)] if second or bar%2 == 0 else []
        if bar % 4 == 3:
            accents += [(2,.72), (3,.88), (4.5,.73)]
        elif second:
            if bar % 4 == 1:
                accents = [(1.5, .74), (3.5, 1.11)]
            elif bar % 4 == 2:
                accents.append((2.5, .87))
            else:
                accents.append((3, .86))
            if bar in (16, 17):
                accents.clear()
        elif bar%4 == 1:
            accents.append((3.5, .86))
        for beat, amplitude in accents:
            score.strike(pos+beat, gain*amplitude)
        gait = ((1,.63), (1.58,.83), (4,.60), (4.53,1)) if bar%2 == 0 else (
            (.55,.66), (2,1), (3.52,.74), (5,.95))
        for j, (beat, weight) in enumerate(gait):
            if (quiet or not second and bar%4 == 1) and j < 2:
                continue
            if bar % 8 == 7 and beat > 3:
                continue
            score.strike(pos+beat, .41*weight*gain, True, (-1)**j*.44)
    return score.space()


RAW = ("-f", "f32le", "-ar", str(RATE), "-ac", "2", "-i", "-")


def measure(audio):
    log = pcm(*RAW, "-af", "ebur128=framelog=verbose:peak=true", "-f", "null", "-",
              data=audio.astype("<f4").tobytes()).stderr.decode(errors="replace")
    level = re.findall(r"\bI:\s*(-?[\d.]+) LUFS", log)
    peak = re.findall(r"Peak:\s*(-?[\d.]+) dBFS", log)
    if not level or not peak:
        raise RuntimeError(log[-900:])
    return float(level[-1]), float(peak[-1])


def export(second):
    track, title, target = (("phase_two", "White Current", -17.7) if second else
                            ("phase_one", "Lost Procession", -18.4))
    audio = compose(second)
    # Rotate the entire loop, including reverb, to start in the quiet trough
    # just ahead of beat one. No fade-in at each repeat.
    tail = audio[-2880:-800]
    cost = np.sum(tail[1:]**2 + 7*np.diff(tail, axis=0)**2, axis=1)
    level, peak = measure(audio)
    audio *= 10**(min(target-level, -1.85-peak)/20)
    path = OUTPUT / (track + ".ogg")
    # Vorbis boundary blocks differ from those in the middle. Select a
    # low-discontinuity cut on the decoded result, not just the source PCM.
    best = None
    for _ in range(8):
        seam = int(np.argmin(cost))
        cost[max(0, seam-56):seam+57] = np.inf
        data = np.roll(audio, 2880 - seam - 1, axis=0).astype("<f4").tobytes()
        for quality in (4.6, 4.1, 3.4, 2.8):
            pcm("-v", "error", "-y", *RAW, "-c:a", "libvorbis", "-q:a", str(quality),
                "-metadata", "artist=Elder Bosses", "-metadata", "title="+title, str(path),
                data=data)
            if path.stat().st_size <= 748_000:
                break
        decoded = np.frombuffer(pcm("-v", "error", "-i", str(path), "-f", "f32le", "-").stdout,
                                dtype="<f4").reshape(-1, 2)
        jump = np.abs(decoded[-1]-decoded[0]).max()
        if best is None or jump < best[0]:
            best = jump, decoded, quality, path.read_bytes()
        if jump < .003:
            break
    jump, decoded, quality, encoded = best
    path.write_bytes(encoded)
    level, peak = measure(decoded)
    p99 = np.percentile(np.abs(np.diff(decoded, axis=0)), 99)
    print(f"{track}: {path.stat().st_size} bytes q{quality}, {len(decoded)/RATE:.4f}s, "
          f"{level:.1f} LUFS, {peak:.1f} dBTP, peak {abs(decoded).max():.4f}, "
          f"wrap delta {jump:.5f} vs p99 {p99:.5f}", flush=True)
    assert len(decoded) == SAMPLES and np.isfinite(decoded).all()
    assert -19 <= level <= -17 and peak <= -0.7 and jump < p99
    return path.stat().st_size


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    total = export(False) + export(True)
    assert total <= 1_500_000
