"""Synthesize the Putrescent Knight's positional effects at 44.1 kHz.

Run python tools/mounted/effects.py with NumPy, SciPy and either FFmpeg
on PATH, FFMPEG pointing to it, or imageio-ffmpeg. No audio inputs.
"""
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / '.workspace-tools/python'))
import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
OUTPUT = ROOT / 'src/main/resources/assets/elder_bosses/sounds/entity/putrescent_knight'


def filtered(samples, band, kind='bandpass'):
    return sosfilt(butter(3, band, btype=kind, fs=RATE, output='sos'), samples)


class Track:
    def __init__(self, seconds, seed):
        self.samples = np.zeros(round(seconds * RATE))
        self.rng = np.random.default_rng(seed)

    def add(self, at, samples):
        start = round(at * RATE)
        target = self.samples[start:start + len(samples)]
        target += samples[:len(target)]

    def air(self, at, length, band, gain, apex=.18):
        """A shaped band of turbulence with a smooth attack and a falling tail."""
        n = round(length * RATE)
        body = filtered(self.rng.normal(size=n+2048), band)[2048:]
        x = np.arange(n) / n
        envelope = np.where(x < apex, x/apex, (1-x)/(1-apex))
        self.add(at, gain * body / body.std() * np.sin(envelope * np.pi/2)**2)

    def ring(self, at, hz, decay, gain, bend=0., attack=.0007):
        """Damped resonant mode. Bend is the pitch excess at the initial strike."""
        t = np.arange(round(RATE * decay * 6)) / RATE
        relax = decay * .52
        phase = hz * (t + bend*relax*(1 - np.exp(-t/relax)))
        env = (1 - np.exp(-t/attack)) * np.exp(-t/decay)
        self.add(at, gain * env * np.sin(2*np.pi*phase))

    def weight(self, at, gain, hz=71):
        self.air(at, .24, (53, 227), .44*gain, .055)
        self.air(at, .11, (120, 550), .26*gain, .07)
        self.ring(at, hz, .063, gain, .77, .0018)
        self.ring(at+.006, 1.82*hz, .041, .48*gain, .33)

    def bone(self, at, gain, scale=1.):
        # Different lengths of hollow bone give a woody clack with a brittle top.
        self.air(at, .032, (540, 4400), gain*.48, .065)
        self.air(at, .063, (230, 1280), gain*.44, .12)
        for hz, decay, strength in [(315,.029,1), (588,.017,.84), (946,.025,.44),
                                    (1393,.012,.34), (2117,.007,.13)]:
            f = hz * scale * self.rng.uniform(.976, 1.024)
            self.ring(at, f, decay, gain*strength, .034)

    def bubble(self, at, hz, gain):
        # A trapped pocket shrinks rapidly as it breaks the surface. Its
        # resonant frequency rises while the displaced liquid splashes back.
        life = min(.030, 10/hz)
        t = np.arange(round(life*5*RATE)) / RATE
        phi = hz * (t + .24*t*t/life)
        env = (1 - np.exp(-t/.0011)) * np.exp(-t/life)
        self.add(at, gain * env * np.sin(2*np.pi*phi))
        self.air(at+.006, life*1.7, (hz, 1.9*hz), gain*.15)

    def froth(self, at, length, gain, count, pitch=1.):
        # Each bubble is a brief upward resonance trailed by an unvoiced splash.
        for _ in range(count):
            start = at + self.rng.uniform(0, length)
            hz = pitch * self.rng.uniform(180, 580)
            life = min(.032, 4.6/hz)
            level = gain * self.rng.uniform(.25, 1.)
            self.ring(start, hz, life, level, -.40, .0013)
            self.air(start, life*3.2, (hz, hz*2.8), level*.32)
        self.air(at, length+.07, (280, 1760), gain*.19)
        self.air(at+.025, length+.10, (1250, 3740), gain*.10)
        for _ in range(1 + count//7):
            self.bubble(at+self.rng.uniform(0, length), self.rng.uniform(280,830)*pitch, gain*.9)

    def hoof(self, at, gain=1., pitch=1., gap=.031):
        # Heel, toe on stone and mud releasing from the rim.
        self.weight(at, gain*.53, 97*pitch)
        self.bone(at+.002, gain*.68, .88*pitch)
        self.bone(at+gap, gain*.43, 1.13*pitch)
        self.froth(at+.025, .117, gain*.39, 12, 1.42)
        self.bubble(at+.101, 489*pitch, .25*gain)

    def arc(self, at, length, gain=1., apex=.29, pitch=1.):
        # The high edge passes first. The wide low wake continues behind it.
        for low, high, level, offset, width in [
                (1320, 3870, .10, -.09, .68), (610, 1690, .30, -.04, .76),
                (240, 730, .53, .01, .85), (79, 282, .68, .10, 1.)]:
            self.air(at, length*width, (low*pitch, high*pitch),
                     gain*level, (apex+offset)/width)

    def mix(self, peak):
        # Short, irregular early reflections from the stone court.
        dry = filtered(self.samples, (44, 6900))
        result = dry.copy()
        wall = filtered(dry, 2300, 'lowpass')
        for delay, gain in [(.0133, .12), (.0219, -.11), (.037, .081),
                            (.0465, .06), (.0631, -.049), (.081, .038)]:
            i = round(delay*RATE)
            result[i:] += wall[:-i] * gain
        # Round very brief impacts before setting the final playback level.
        result = np.tanh(result / np.max(np.abs(result)) * 1.3)
        for edge, seconds in [(result,.002), (result[::-1],.043)]:
            n = round(RATE*seconds)
            edge[:n] *= np.sin(np.linspace(0, np.pi/2, n))**2
        # A sustained swell should leave as much room for the score as a clack.
        rms = np.sqrt(np.mean(result**2))
        return result * (peak/max(np.max(np.abs(result)), rms/.19))


def sounds():
    for index, pitch, gap in [(1,.93,.047), (2,1.08,.029)]:
        s = Track(.29, 101+index)
        s.hoof(.006, 1, pitch, gap)
        yield f'hoof_{index}', s.mix(.57)

    # The steed breaks the surface about half a second before it charges.
    s = Track(.68, 104)
    s.froth(.005, .23, .81, 24, .92)
    s.bubble(.015, 326, .89)
    s.bubble(.097, 612, .93)
    s.air(.03, .48, (67, 310), .34, .46)
    s.froth(.16, .21, .34, 20, 1.86)
    s.hoof(.245, .78, .86)
    s.hoof(.377, 1., 1.03, .019)
    yield 'emerge', s.mix(.71)

    s = Track(.76, 105)
    s.arc(0, .68, .68, .44, .73)
    for i, t in enumerate([.009, .111, .278, .366, .507]):
        s.hoof(t, [.67,.82,1,.82,.52][i], .82 + .18*(i%2), .024)
    yield 'charge', s.mix(.78)

    for index, length, pitch, apex in [(1,.385,1.17,.25), (2,.47,.81,.33)]:
        s = Track(length+.055, 110+index)
        s.arc(0, length, 1., apex, pitch)
        s.air(.017, length*.52, (490*pitch, 580*pitch), .29, .30)
        s.bone(.009, .21, .87)
        s.froth(length*.41, length*.27, .20, 8, 1.47)
        yield f'swing_{index}', s.mix(.65)

    s = Track(.87, 113)
    s.arc(0, .129, .74, .28, .78)
    s.weight(.034, 1.86, 58)
    s.bone(.037, 1.25, .65)
    s.bone(.059, .62, 1.62)
    s.air(.067, .61, (51, 196), .47, .12)
    s.froth(.071, .19, .48, 26, 1.21)
    for t in [.142, .211, .315, .351, .438, .596]:
        s.bone(t, .28*(1-t), s.rng.uniform(1.19, 2.02))
    yield 'cleave', s.mix(.82)

    # Flights last exactly 20 ticks each. The returning rotation tightens
    # and gains weight until the catch, without reversing any samples.
    for returning in (False, True):
        s = Track(1., 115+int(returning))
        if not returning:
            s.bone(.003, .53, .89)
            s.weight(.014, .42)
        for i, t in enumerate([.0,.145,.30,.47,.68]):
            spin = 4-i if returning else i
            length = .203 + spin*.023
            start = .993-t-length if returning else t
            s.arc(start, length, .78**spin, .36 if returning else .23,
                  (1.28 if returning else 1.04) - .095*spin)
        s.air(.0, .99, (119, 388), .29, .88 if returning else .16)
        yield 'recall' if returning else 'throw', s.mix(.67)

    s = Track(.39, 117)
    s.weight(.005, 1.1, 88)
    s.bone(.009, .93, .85)
    s.bone(.031, .48, 1.32)
    s.ring(.018, 371, .061, .26, .019)
    s.froth(.039, .086, .29, 8, 1.21)
    yield 'catch', s.mix(.75)

    s = Track(.61, 120)
    s.froth(.0, .11, .57, 14, .84)
    s.air(.012, .35, (97, 387), .72, .15)
    s.air(.065, .36, (580, 3140), .18, .39)
    s.froth(.057, .29, .63, 61, 1.48)
    s.froth(.285, .145, .37, 22, 2.48)
    yield 'spit', s.mix(.69)

    # The submerged pillar rises over 44 ticks, ending on the first wave.
    s = Track(2.2, 121)
    s.weight(.007, 1.26, 66)
    s.froth(.066, .39, .39, 27, .83)
    s.air(0, 2.17, (50, 179), .46, .71)
    for i, start in enumerate([.08,.48,.89,1.27,1.57]):
        f = 98 + i*21
        s.air(start, .60, (f, f+38), .28, .61)
        s.air(start, .56, (f*2.05, f*2.33), .14, .53)
        s.air(start, .59, (f*3, f*6.2), .088, .72)
    s.air(.82, 1.35, (920, 2480), .076, .81)
    yield 'rise', s.mix(.66)

    s = Track(.98, 122)
    s.weight(.018, 1.19, 56)
    s.arc(.002, .63, .86, .17, .77)
    s.air(.084, .78, (184, 697), .23, .11)
    s.froth(.09, .30, .29, 25, 1.42)
    s.froth(.34, .28, .17, 20, 2.14)
    yield 'wave', s.mix(.74)

    # At defeat the lower body sinks first. A second quieter group of bubbles
    # marks the rider following it under, with silence before removal at 70t.
    s = Track(3.26, 125)
    s.bone(.009, .59, .54)
    s.weight(.042, 1.10, 65)
    s.air(.09, 1.41, (52, 165), .31, .33)
    for t in [.14, .24, .43, .57, .62, .78, .97]:
        s.bone(t, .42*(1.15-t*.63), s.rng.uniform(.55,1.1))
    for t, gain in [(1.21, 1.), (2.29, .61)]:
        s.weight(t+.125, gain, 57)
        s.froth(t, .33*gain, .40*gain, 28, 1.08*gain)
        s.air(t+.14, .66, (75, 276), .33*gain, .22)
        s.froth(t+.24, .52, .43*gain, 32, .76)
    s.bubble(2.88, 276, .34)
    s.bubble(3.03, 420, .18)
    s.bubble(3.12, 690, .095)
    yield 'collapse', s.mix(.79)

    # Splintering frost: short inharmonic pairs punctuate the initial crack.
    s = Track(.59, 126)
    s.air(.004, .18, (540, 3940), .49, .05)
    s.air(.011, .29, (126, 570), .49, .05)
    for t in [.004,.018,.042,.077,.089,.136,.197,.213,.304,.368]:
        f = s.rng.uniform(970, 2190)
        gain = .53*np.exp(-t*4.3)
        s.ring(t, f, .028, gain, .008)
        s.ring(t, f*1.63, .015, gain*.48, -.012)
        s.air(t, .038, (900, 5260), gain*.54, .08)
    yield 'frost', s.mix(.6)

    s = Track(.91, 127)
    s.bone(.005, .73, .71)
    s.weight(.011, .71, 90)
    for t in [.052,.081,.138,.23,.267,.319,.353,.46,.485,.553,.612,.738]:
        s.bone(t, .6*(1-t), s.rng.uniform(.84, 1.85))
        s.bone(t+s.rng.uniform(.016,.041), .23*(1-t), s.rng.uniform(1.7,2.35))
    s.weight(.333, 1., 58)
    s.froth(.345, .21, .22, 18, 1.26)
    yield 'stagger', s.mix(.75)


def main():
    executable = os.environ.get('FFMPEG') or shutil.which('ffmpeg')
    if not executable:
        import imageio_ffmpeg
        executable = imageio_ffmpeg.get_ffmpeg_exe()

    def convert(data, *args):
        return subprocess.run([executable, '-nostdin', '-v', 'error', *args, 'pipe:1'],
                              input=data, stdout=subprocess.PIPE, check=True).stdout

    encoded = {}
    for name, samples in sounds():
        ogg = convert(samples.astype('<f4').tobytes(), '-f', 'f32le', '-ar', str(RATE), '-ac', '1',
                      '-i', 'pipe:0', '-c:a', 'libvorbis', '-q:a', '4', '-fflags', '+bitexact', '-f', 'ogg')
        header = ogg.index(b'\x01vorbis') + 11
        assert ogg[header] == 1 and int.from_bytes(ogg[header+1:header+5], 'little') == RATE, name
        pcm = np.frombuffer(convert(ogg, '-i', 'pipe:0', '-f', 'f32le'), dtype='<f4')
        peak = np.max(np.abs(pcm))
        db = 10*np.log10(np.mean(pcm**2))
        assert abs(len(pcm)-len(samples)) < 2048 and np.isfinite(pcm).all(), name
        assert .2 < peak < .93 and -30 < db < -13, name
        print(f'{name:10s} {len(pcm)/RATE:.3f}s  peak {peak:.3f}  RMS {db:.1f} dBFS  {len(ogg)} bytes')
        encoded[name] = ogg

    total = sum(map(len, encoded.values()))
    assert len(encoded) == 16 and total < 330_000
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in encoded.items():
        (OUTPUT / (name+'.ogg')).write_bytes(data)
    print(f'{total} bytes total, verified mono Vorbis at {RATE} Hz')


if __name__ == '__main__':
    main()
