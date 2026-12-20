"""Retarget an expanded c5020 skeleton to the mounted Blockbench rig. No game archives needed."""
from __future__ import annotations

import argparse
import csv
import hashlib
import io
import json
from pathlib import Path
import struct
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / '.workspace-tools/python'))
import numpy as np
from scipy.spatial.transform import Rotation
from source_skeleton import SourceSkeleton
from motion_timing import DURATIONS, plan

REFERENCE = ROOT / 'docs/assets/reference/elden_ring/putrescent_knight'
BANK = ROOT / 'src/main/resources/assets/elder_bosses/boss/mounted_trial/motion.bin'
CACHE = ROOT / 'build/putrescent-review/hkx'
RATE = 3  # per tick, i.e. 60 samples per second
AXES = np.diag([1., 1., -1.])
SOURCE = ('Horse_Root Horse_Pelvis Horse_Spine Horse_Saddle Horse_Spine2 Horse_Neck Horse_Head '
          'Horse_L_UpperArm Horse_R_UpperArm Horse_L_Hand Horse_R_Hand '
          'Root Pelvis Spine Spine1 Spine2 Neck Neck1 Neck2 Neck3 Head '
          'R_UpperArm R_Forearm R_Hand R_Sword L_UpperArm L_Forearm L_Hand L_Sword').split()
JOINTS = ('WAIST BODY SPINE NAPE HEAD SHOULDER_L ELBOW_L HAND_L '
          'SHOULDER_R ELBOW_R HAND_R CLEAVER FRAME NECK HOOF_L HOOF_R').split()


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def timeline(move):
    return [plan(move, step / RATE) for step in range(DURATIONS[move] * RATE + 1)]


def collect(rig, reference, tracks):
    """Gather requests per HKX so short/long branches and variants share a single decode."""
    keys = {}
    for timeline_ in tracks.values():
        for blend in timeline_:
            if not blend or abs(sum(w for _, _, w in blend) - 1) > .00001:
                raise ValueError(f'Bad blend {blend}')
            for clip, frame, weight in blend:
                keys.setdefault(clip, set()).add(frame)
    keys.setdefault(20, set()).add(0.)
    with (reference / 'analysis/tae_bindings.csv').open(encoding='utf-8-sig') as stream:
        bindings = {int(row['tae_id']): int(row['hkx_id']) for row in csv.DictReader(stream)}
    CACHE.mkdir(exist_ok=True, parents=True)
    inputs = reference / 'expanded/chr'
    signature = digest(next(inputs.glob('*.anibnd/skeleton.hkx'))) + digest(Path(__file__).with_name('source_skeleton.py'))
    sources, result = {}, {}
    for event, samples in sorted(keys.items()):
        clip = bindings[event]
        path = rig.clips[clip]
        frames = np.array(sorted(samples), dtype=float)
        sha = digest(path)
        compendium = digest(next(path.parent.glob('*.compendium')))
        identity = hashlib.sha256((signature + sha + compendium + str(SOURCE)).encode() + frames.tobytes()).hexdigest()
        cache = CACHE / f'{event}-{identity[:16]}.npz'
        if not cache.exists():
            print(f'{event} -> {path.name} ({len(frames)} samples)', flush=True)
            pos, rotation = rig.sample(clip, frames, SOURCE)
            np.savez(cache, pos=pos, rotation=rotation)
        with np.load(cache) as data:
            p = data['pos'] @ AXES * 13.5
            r = AXES @ data['rotation'] @ AXES
        result[event] = {frame: (p[i], r[i]) for i, frame in enumerate(frames)}
        sources[event] = dict(hkx=clip, file=path.name, sha256=sha, samples=len(frames))
    return result, sources


def rot(axes, degrees):
    return Rotation.from_euler(axes, degrees, degrees=True).as_matrix()


def transform(r, v):
    return np.einsum('...ij,...j->...i', r, v)


def mix(a, b, w):
    return a + (b-a) * np.asarray(w)[..., None]


def blend_rot(a, b, w):
    """Interpolate shortest arcs. Leading dimensions are independent joints or samples."""
    d = np.swapaxes(a, -1, -2) @ b
    step = Rotation.from_matrix(d.reshape(-1,3,3)).as_rotvec()
    amount = np.broadcast_to(w, d.shape[:-2]).reshape(-1,1)
    return a @ Rotation.from_rotvec(step * amount).as_matrix().reshape(d.shape)


def crossfade(a, b, w):
    """Blend a sequence without reversing the arc when a turning bone crosses 180 degrees."""
    d = np.swapaxes(a, -1, -2) @ b
    q = Rotation.from_matrix(d.reshape(-1,3,3)).as_quat().reshape(*d.shape[:-2],4)
    # Choose the shorter arc at mid-fade, then unwrap backwards and forwards.
    flips = (q[1:]*q[:-1]).sum(-1) < 0
    q[1:] *= np.cumprod(np.where(flips, -1., 1.), axis=0)[...,None]
    middle = np.argmin(np.abs(w - .5))
    q *= np.where(q[middle,...,3:4] < 0, -1., 1.)
    v = q[...,:3]
    angle = 2 * np.arctan2(norm(v), q[...,3])
    log = unit(v) * (angle * w[:,None])[...,None]
    return a @ Rotation.from_rotvec(log.reshape(-1,3)).as_matrix().reshape(d.shape)


def ease(t, a, b):
    u = np.clip((t-a)/(b-a), 0., 1.)
    return u*u*(3-2*u)


def norm(v):
    return np.linalg.norm(v, axis=-1)


def unit(v):
    return v / np.maximum(1e-8, norm(v)[...,None])


def limit(v, maximum):
    return v * np.minimum(1., maximum / np.maximum(1e-8, norm(v)))[...,None]


def poses(samples, requests):
    p, r = (np.stack(v) for v in zip(*(samples[req[0][0]][req[0][1]] for req in requests)))
    # plan() emits at most two sources. Each continuous overlap is a separate fade.
    for group in runs(np.array([len(req) == 2 for req in requests])):
        other = [requests[i][1] for i in group]
        q, s = (np.stack(v) for v in zip(*(samples[k][f] for k,f,_ in other)))
        w = np.array([amount for _,_,amount in other])
        p[group] = mix(p[group], q, w[:,None])
        r[group] = crossfade(r[group], s, w)
    return p, r


def runs(mask):
    indices = np.flatnonzero(mask)
    if len(indices):
        yield from np.split(indices, np.where(np.diff(indices) > 1)[0] + 1)


def clamp_rotation(r, degrees):
    angle = np.rad2deg(Rotation.from_matrix(r).magnitude())
    return blend_rot(np.eye(3), r, np.minimum(1., degrees/np.maximum(.01, angle)))


def align_y(up, reference):
    """Project the reference's outward blade direction onto the grip's normal plane."""
    z = unit(np.cross(reference[..., 0], up))
    return np.stack((np.cross(up, z), up, z), axis=-1)


# Source pass-by swings continue behind the rider. In MC these attacks are made
# from a stationary saddle. Turn the complete upper rig as one around the seat
# to present the edge along the warned lane without breaking either grip.
# Values: degrees, beginning of windup, full turn, release, end of recovery.
SEAT_TURNS = {
    'SWEEP': (-108, 4, 17, 21, 35),
    'BACKSWING': (-68, 4, 15, 19, 30),
    'SLAM': (-15, 12, 26, 34, 44),
    'CRUSH': (-81, 2, 13, 41, 55),
    'PUNISH': (-92, 5, 18, 32, 43),
    'WHIRL': (-57, 12, 26, 64, 81),
}


def rush_throw(t, hub, blade, weights):
    # 3011's left socket travels more than 20 source units away from the
    # saddle. Fit the spinning crescent to MountedTechnique.cuttingEdge,
    # measured from its visual centre (12 px inside the grip chord).
    s = np.clip((t - 19) / 15, 0, 1)
    arch = 4*s*(1-s)
    flight = ease(t, 15, 19) - ease(t, 34, 39)
    centre = np.column_stack((3*np.sin(2*np.pi*s), 12 + 4*arch + 5*ease(t,31,34), 24 + 60*arch))
    spin = rot('y', (140 + 720*s)[:,None]) @ rot('x', -66)
    # Keep the launch and catch continuous even if the intermediate wrist
    # poses cross the shortest-arc boundary. Free both hands during flight.
    for group in runs((flight > 0) & (flight < 1)):
        blade[group] = crossfade(blade[group,None], spin[group,None], flight[group])[:,0]
    blade[flight == 1] = spin[flight == 1]
    weights *= 1 - flight[:,None]
    return mix(hub, centre + 12*spin[...,0], flight)


def retarget(move, requests, source, return_horse=None):
    p, r = poses(source, requests)
    ref, bind = source[20][0.]
    t = np.arange(len(p)) / RATE
    duration = DURATIONS[move]
    split = move in ('SPLIT', 'SHORT_SPLIT')
    phase = t + 28*(t >= 64) if move == 'SHORT_SPLIT' else t
    horse_only = move.startswith('MOUNT_')
    # Match the common guard only over the seams of truncated / branching actions.
    if move not in ('IDLE','DORMANT','APPROACH') and not horse_only:
        w = ease(t, 0, 7 if move == 'BACKSWING' else min(4, duration/4))
        if move != 'DEFEATED':
            w *= 1 - ease(t, duration-min(6, duration/4), duration)
        p = mix(ref, p, w[:,None])
        for group in runs(w < 1):
            r[group] = crossfade(bind, r[group], w[group])

    ix = SOURCE.index
    delta = r @ bind.transpose(0,2,1)
    def d(k):
        return delta[:, ix(k)]

    def point(k):
        return p[:, ix(k)]

    def diff(k):
        return point(k) - ref[ix(k)]

    def relative(k, parent, target, follow):
        # Preserve FK translation in the moving parent frame. Only the rest offset changes.
        correction = np.array(target) - (ref[ix(k)] - ref[ix(parent)])
        return point(k) - point(parent) + transform(d(follow), correction)

    joints = {}
    def put(k, pos, rot=np.eye(3), value=0.):
        joints[k] = (pos, np.broadcast_to(rot, (len(t),3,3)), np.broadcast_to(value, t.shape))

    # Saddle motion is local. Master/extracted travel, dive, jump and the tall column
    # have independent world paths in Minecraft, so never add them a second time.
    pulse = move == 'PULSE'
    rise = np.clip((point('Horse_Spine')[:,1] - 23) / 83, 0, 1) if pulse else np.zeros_like(t)
    frame_delta = diff('Horse_Spine') + transform(d('Horse_Spine'), -ref[ix('Horse_Spine')] + [0,24,0])
    frame_delta += ref[ix('Horse_Spine')]
    frame = np.clip(frame_delta, [-6, 13, -6], [6, 33, 6])
    frame[:,1] = 24 + np.clip((frame_delta[:,1] - 24 - rise*83) * .60, -10, 9)
    body = clamp_rotation(d('Horse_Spine'), 65)
    if split:
        # Reuse the entrance of the detached horse while its original parent is submerged.
        # The source saddle is live again at the end of the vault.
        mounted = (1 - ease(phase, 5, 12)) + ease(phase, 110, 114)
    elif horse_only:
        mounted = ease(t, 0, 4) * (1-ease(t,duration-7,duration-1))
    else:
        mounted = np.ones_like(t)
    frame = mix(np.array([0,24,0]), frame, mounted)
    body = blend_rot(np.eye(3), body, mounted)
    put('FRAME', frame, body, rise)
    neck = frame + transform(body, [0,5,15])
    bend = blend_rot(d('Horse_Neck'), d('Horse_Head'), .65)
    angle = blend_rot(np.eye(3), clamp_rotation(bend, 82), mounted) @ rot('y', -13)
    if move == 'SPIT':
        # 3013 rears vertically. Keep the lift but pitch the mouth towards the horizontal
        # MC lane through the five-tick windup and the active stream.
        aim = ease(t, 13, 18) * (1-ease(t, 28, 35))
        pitch = np.arctan2(neck[:,1]-16*1.45, 21) + np.arctan2(4, 24)
        target = Rotation.from_euler('YX', np.c_[np.arctan2(-neck[:,0], 21), pitch]).as_matrix()
        angle = blend_rot(angle, target, .95*aim)
    put('NECK', neck, angle)
    for suffix, key, sign in [('L','Horse_R_Hand',-1), ('R','Horse_L_Hand',1)]:
        heel = d(key)
        rest = np.array([4.75*sign,0,11])
        ground = point(key) + transform(heel, rest - ref[ix(key)])
        ground[:,1] -= 83*rise
        if horse_only or move == 'GALLOP':
            # The charge compresses a gallop into a short lane. Filter the extended
            # toe offset over +/- one tick without delaying the hoofbeats.
            kernel = np.array([1, 2, 3, 4, 3, 2, 1]) / 16
            ground = np.apply_along_axis(lambda x: np.convolve(np.pad(x, 3, mode='edge'),
                                                   kernel, mode='valid'), 0, ground)
        # The block foot is shorter than the source pastern. Preserve high kicks but
        # keep a planted foot above a solid tread and within the two foreleg lengths.
        foot = mix(rest, ground, mounted)
        socket = frame + transform(body, [rest[0],0,11])
        foot = socket + limit(foot - socket, 26)
        foot[:,1] = np.maximum(foot[:,1] - .3, 0.)
        put('HOOF_'+suffix, foot, blend_rot(np.eye(3), clamp_rotation(heel, 65),
                                           mounted * ease(foot[:,1], 0, 6)))

    pelvis = point('Pelvis')
    waist = frame + transform(body, [0,12,0])
    # Keep the rider seated through the increasingly exaggerated spine motion.
    waist += limit((diff('Pelvis') - diff('Horse_Saddle')) * [.47,.67,.47], 6)
    if split:
        free = ease(phase, 5, 12) - ease(phase, 111, 114)
        hip = pelvis.copy()
        hip[:,0] = np.clip(hip[:,0] * .55, -7,7)
        hip[:,2] = 0  # MountedPattern.rider consumes both roll paths
        hip[:,1] = np.clip(hip[:,1], 18, 56)
        # Jump height is already in the server path. Keep the initial push and landing compression.
        hip[:,1] = mix(hip[:,1,None], np.clip(34 + (pelvis[:,1,None]-36)*.045, 28, 40),
                        1-ease(phase,24,32))[:,0]
        waist = mix(waist, hip, free)
    elif pulse:
        waist[:,1] = 36 + 48*rise + np.clip((pelvis[:,1]-36-101*rise)*.4, -3, 4)
    elif move=='DEFEATED':
        waist[:,1] = np.maximum(3, pelvis[:,1])
    put('WAIST', waist, d('Pelvis'))

    # Fit the rib cage and articulated neck, preserving their lengths even during a roll.
    torso = waist + unit(relative('Spine2','Pelvis',[8,10,10],'Spine2')) * np.sqrt(264)
    rib = d('Spine2') @ rot('ZX', [-23,12])
    put('BODY', torso, rib)
    spine = torso + transform(rib,[0,11,0])
    base = rot('ZX',[-23,12]) @ rot('ZYX',[23,18,57])
    lower = d('Neck') @ base
    upper = d('Neck2') @ base @ rot('x',-19.44)
    head = d('Head') @ base @ rot('XY',[-66,-27])
    put('SPINE', spine, lower)
    nape = spine + transform(lower,[0,7.3,6])
    put('NAPE', nape, upper)
    put('HEAD', nape + transform(upper,[0,-2.8,8.5]), head)

    # R in the authored skeleton is the high hand (-X, renderer instance zero).
    arms = []
    for side, target in [('R',[-13,13,7]),('L',[14,0,0])]:
        shoulder = torso + relative(side+'_UpperArm', 'Spine2', target, 'Spine2')
        elbow = shoulder + point(side+'_Forearm') - point(side+'_UpperArm')
        wrist = elbow + point(side+'_Hand') - point(side+'_Forearm')
        gap = norm(point(side+'_Hand') - point(side+'_Sword'))
        arms.append((shoulder, elbow, wrist, gap, d(side+'_Hand'), d(side+'_Sword')))

    # The sword sockets move away from the free hand on one-handed attacks.
    # Follow the attached socket, not whichever arm used to lead the synthetic swing.
    high, low = arms
    weights = np.stack([1-ease(a[3], 5, 13) for a in arms],axis=1)
    # When both sockets detach briefly (3009), keep the last attached hand as the pivot.
    primary = np.argmin([high[3],low[3]],axis=0)
    detached = np.minimum(high[3],low[3]) > 13
    for i in np.flatnonzero(detached):
        if i > 0:
            primary[i] = primary[i-1]
    weights[np.arange(len(t)),primary] = 1
    weights = np.apply_along_axis(lambda x: np.convolve(np.pad(x, 2, mode='edge'),
                                       np.array([1,2,3,2,1])/9, mode='valid'), 0, weights)
    weights /= weights.max(axis=1,keepdims=True)
    hand_axis = unit(ref[ix('R_Hand')]-ref[ix('L_Hand')])
    blade_bind = align_y(hand_axis, rot('YX',[150,-34]))
    fraction = weights[:,1] / weights.sum(axis=1)
    blade = blend_rot(high[5],low[5],fraction) @ blade_bind
    # The hidden socket spins independently while neither palm controls it.
    # Carry the last real grip to the next one instead of following the hidden node.
    for group in runs(detached):
        first, last = group[0]-1, group[-1]+1
        if first >= 0 and last < len(t):
            blade[group] = blend_rot(np.broadcast_to(blade[first],blade[group].shape),
                                     blade[last], (group-first)/(last-first))
    # During a two-handed grip the shaft must run exactly between the two wrists.
    both = np.min(weights,axis=1)
    direction = unit(high[2]-low[2])
    good = (norm(np.cross(blade[...,0],direction)) > .1) & (norm(high[2]-low[2]) > 12)
    both *= good
    if np.any(good):
        blade[good] = blend_rot(blade[good], align_y(direction[good],blade[good]), both[good])
    hub = mix(high[2]-18*blade[...,1], low[2]+18*blade[...,1], fraction)
    if move == 'RUSH_THROW':
        hub = rush_throw(t, hub, blade, weights)
    # Limit penetration of the larger block edge. Use one correction for both sockets.
    edge_y = hub[:,1] - np.maximum.reduce([25*blade[:,1,0], 23*np.abs(blade[:,1,1]),
                                         18*blade[:,1,0]+16*np.abs(blade[:,1,1])])
    hub[:,1] += np.clip(.5-edge_y,0,19)
    put('CLEAVER',hub,blade)
    for i,suffix in enumerate(('L','R')):
        shoulder, elbow, wrist, gap, palm, _ = arms[i]
        put('SHOULDER_'+suffix, shoulder)
        put('ELBOW_'+suffix, elbow)
        put('HAND_'+suffix, wrist, palm, weights[:,i])

    if move in SEAT_TURNS:
        degrees, start, hold, release, end = SEAT_TURNS[move]
        yaw = degrees * (ease(t, start, hold) - ease(t, release, end))
        if move == 'CRUSH':
            # A140 sweeps around the flank: centre its arc on the warned
            # sector, then unwind into A141's frontal two-handed slam.
            yaw -= 51 * (ease(t, start, hold) - ease(t, 18, 29))
        spin = rot('y', yaw[:,None])
        for k in JOINTS[:12]:
            a,b,v = joints[k]
            put(k, waist + transform(spin, a-waist), spin @ b, v)

    if move == 'REVERSE_SWEEP':
        # The half-turn after A190 lives in 3017's extractedMotion, outside
        # the bone tracks. Continue the pivot into guard so the next move
        # starts on the server's facing without snapping back 180 degrees.
        yaw = 180 * (ease(t, 29, 37) + ease(t, 39, 48))
        spin = rot('y', yaw[:,None])
        for k in JOINTS:
            a,b,v = joints[k]
            put(k, transform(spin, a), spin @ b, v)

    # MOUNT_A/B are independent actors. Strip the hidden rider (including unused sword
    # transforms), and keep its spawn/despawn synchronized to the MC charge.
    if horse_only:
        for k in JOINTS[:12]:
            put(k,np.zeros_like(frame))
    if split and return_horse is not None:
        # The visible proxy runs in at 95 while the original horse is still underground.
        # Reuse the start of its charge, then hand back the saddle to 3033 before tick 114.
        step = np.clip(np.rint((phase-95)*RATE).astype(int), 0, 13*RATE)
        amount = ease(phase, 95, 98) * (1 - ease(phase, 105, 112))
        for k in ('FRAME','NECK','HOOF_L','HOOF_R'):
            q,s,_ = return_horse[k]
            a,b,v = joints[k]
            put(k, mix(a,q[step],amount), blend_rot(b,s[step],amount), v)
    return joints


def pack(joints):
    count = len(joints['WAIST'][0])
    data = np.empty((count,len(JOINTS),8),dtype=float)
    for i,key in enumerate(JOINTS):
        position, rotation, scalar = joints[key]
        data[:,i,:3] = position*128
        data[:,i,3:7] = Rotation.from_matrix(rotation).as_quat()*32767
        data[:,i,7] = scalar*128
    if not np.isfinite(data).all() or np.abs(data).max()>32767.49:
        raise ValueError('Non-finite or out-of-range joint data')
    return np.rint(data).astype('>i2').tobytes()


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--reference', type=Path, default=REFERENCE)
    ap.add_argument('--output', type=Path, default=BANK)
    args = ap.parse_args()
    source = SourceSkeleton(args.reference / 'expanded/chr')
    tracks = {m:timeline(m) for m in DURATIONS}
    samples, sources = collect(source, args.reference, tracks)
    stream = io.BytesIO()
    stream.write(struct.pack('>4sH', b'PKA1',len(tracks)))
    summary = {}
    charge = retarget('MOUNT_A', tracks['MOUNT_A'], samples)
    for move, requests in tracks.items():
        joints = charge if move == 'MOUNT_A' else retarget(move, requests, samples, charge)
        name = move.encode('ascii')
        stream.write(struct.pack('>B',len(name)) + name + struct.pack('>HB',len(requests),RATE))
        stream.write(pack(joints))
        clips = {sources[event]['hkx'] for req in requests for event,frame,w in req if w>0}
        if move in ('SPLIT', 'SHORT_SPLIT'):
            clips.add(sources[1003000]['hkx'])
        summary[move] = dict(ticks=DURATIONS[move],samples=len(requests),hkx=sorted(clips))
    data = stream.getvalue()
    args.output.parent.mkdir(exist_ok=True,parents=True)
    args.output.write_bytes(data)
    report = dict(joints=JOINTS, samples_per_tick=RATE, sha256=hashlib.sha256(data).hexdigest(),
                  bytes=len(data), sources=sources, tracks=summary)
    (CACHE.parent/'retarget-report.json').write_text(json.dumps(report,indent=2)+'\n', encoding='utf8')
    print(f'{len(sources)} HKX -> {len(summary)} tracks, {len(data):,} bytes')


if __name__ == '__main__':
    main()

