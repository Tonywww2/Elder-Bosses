"""Remake Aeonia from c2120's weighted petal mesh; source assets stay read-only.

The full source mesh is evidence only. Runtime output uses a new folded strip
topology and baked opening shapes, never a live 192-bone skinning operation.
"""
from pathlib import Path
import base64
from collections import defaultdict
import hashlib
import io
import json
import struct
import sys
import uuid
import numpy as np
from scipy.spatial.transform import Rotation

ROOT = Path(__file__).resolve().parents[3]
WORK = ROOT / 'tools/malenia-source'
REF = ROOT / 'docs/assets/reference/elden_ring/malenia/aeonia'
B = np.diag([-1., 1., 1.])


def read(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(',', ':'), allow_nan=False) + '\n', encoding='utf-8')


def channel(values, times, neutral):
    if not values:
        return np.tile(neutral, (len(times), 1))
    pairs = sorted((float(k), v) for k, v in values.items())
    kt, kv = zip(*pairs)
    return np.array([np.interp(times, kt, np.array(kv, dtype=float)[:, a]) for a in range(3)]).T


def source_poses(times):
    source = read(REF / 'source_flower.json')
    mesh = source['meshes'][0]
    rig = read(WORK / 'rig/source_bone_map.json')['bones']
    geometry = {b['name']: b for b in read(WORK / 'geo/source_rig_calibration.geo.json')['minecraft:geometry'][0]['bones']}
    animation = next(iter(read(WORK / 'animations/source_0003019.animation.json')['animations'].values()))
    matrices = {}
    skins = {}
    for bone in rig:
        index, parent = bone['source_index'], bone['source_parent_index']
        bind = np.array(bone['geometry_pivot'])
        parent_bind = np.array(rig[parent]['geometry_pivot']) if parent >= 0 else 0
        name = bone['transform_bone_name']
        tracks = animation['bones'].get(name, {})
        angles = channel(tracks.get('rotation'), times, [0, 0, 0]) + geometry[name]['rotation']
        scale = channel(tracks.get('scale'), times, [1, 1, 1])
        pos = channel(tracks.get('position'), times, [0, 0, 0]) + bind - parent_bind
        local = np.tile(np.eye(4), (len(times), 1, 1))
        rotation = B @ Rotation.from_euler('xyz', angles * [-1, -1, 1], degrees=True).as_matrix() @ B
        inverse = Rotation.from_quat(bone['bind_world_quaternion_xyzw']).as_matrix().T
        local[:, :3, :3] = (rotation * scale[:, None, :]) @ inverse
        local[:, :3, 3] = pos
        matrices[index] = matrices[parent] @ local if parent >= 0 else local
        skin = matrices[index].copy()
        skin[:, :3, 3] -= np.einsum('nij,j->ni', skin[:, :3, :3], bind)
        skins[bone['source_name']] = skin
    result = np.zeros((len(times), len(mesh['vertices']), 3))
    for vi, vertex in enumerate(mesh['vertices']):
        point = np.array(vertex['position']) * 16
        for bi, weight in zip(vertex['bones'], vertex['weights']):
            if weight <= 0:
                continue
            matrix = skins[source['bones'][bi]['name']]
            result[:, vi] += weight * (np.einsum('nij,j->ni', matrix[:, :3, :3], point) + matrix[:, :3, 3]) / 16
    assert np.isfinite(result).all()
    return source, result


def inspect_source():
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    from mpl_toolkits.mplot3d.art3d import Poly3DCollection
    times = [3.5, 4.5, 5., 5.5, 6., 7., 9., 12.]
    source, poses = source_poses(times)
    triangles = np.array(source['meshes'][0]['indices']).reshape(-1, 3)
    fig = plt.figure(figsize=(16, 8), facecolor='#16212a')
    for i, (t, vertices) in enumerate(zip(times, poses)):
        print(t, 'min/max', vertices.min(0).round(3), vertices.max(0).round(3))
        # Plot world Y vertically (matplotlib Z); retain the uncorrected source.
        v = vertices[:, [0, 2, 1]]
        ax = fig.add_subplot(2, 4, i + 1, projection='3d', facecolor='#16212a')
        ax.add_collection3d(Poly3DCollection(v[triangles], facecolors='#d9683e', edgecolors='#863d30', linewidths=.08))
        ax.set(xlim=(-24, 24), ylim=(-24, 24), zlim=(-13, 18), title=f'Source 3019 / {t}s')
        ax.title.set_color('white')
        ax.set_box_aspect((48, 48, 31)); ax.view_init(elev=24, azim=-60); ax.set_axis_off()
    fig.tight_layout()
    fig.savefig(REF / 'source-opening.png', dpi=120)
    plt.close(fig)


def export_source(source, open_pose):
    """Inspection-only OBJ exports retain the original topology and UVs."""
    from PIL import Image
    mesh = source['meshes'][0]
    dds = bytearray((REF / 'c2120_Arts_Petal_a_h.dds').read_bytes())
    assert struct.unpack_from('<I', dds, 128)[0] == 72  # BC1 sRGB
    struct.pack_into('<I', dds, 128, 71)  # Pillow's BC1 decoder; bytes are unchanged
    Image.open(io.BytesIO(dds)).save(REF / 'c2120_Arts_Petal_a_h.png')
    (REF / 'aeonia_source.mtl').write_text('newmtl Arts_Petal\nKd 1 1 1\nmap_Kd c2120_Arts_Petal_a_h.png\n', encoding='utf-8')
    for name, points in [('source_bind', [v['position'] for v in mesh['vertices']]), ('source_open_8_5s', open_pose)]:
        lines = ['# c2120 mesh 28; original geometry and UVs', 'mtllib aeonia_source.mtl', 'usemtl Arts_Petal']
        lines.extend('v ' + ' '.join(f'{v:.7f}' for v in p) for p in points)
        lines.extend(f"vt {v['uv'][0]:.7f} {1-v['uv'][1]:.7f}" for v in mesh['vertices'])
        triangles = np.array(mesh['indices']).reshape(-1, 3)
        lines.extend('f ' + ' '.join(f'{i+1}/{i+1}' for i in face) for face in triangles)
        (REF / (name + '.obj')).write_text('\n'.join(lines) + '\n', encoding='utf-8')


def remake():
    from PIL import Image
    # Preserve independent source petal opening; hold before the authored wilt.
    times = np.array([5.1, 5.2, 5.35, 5.55, 5.9, 6.4, 7., 7.7, 8.5])
    source, poses = source_poses(times)
    export_source(source, poses[-1])
    mesh = source['meshes'][0]
    petals = defaultdict(list)
    for i, vertex in enumerate(mesh['vertices']):
        bi = vertex['bones'][int(np.argmax(vertex['weights']))]
        name = source['bones'][bi]['name'].rsplit('_', 1)[0]
        assert name.startswith('Xtra_Petal_')
        petals[name].append(i)
    assert len(petals) == 32
    # Broad folded planes followed by shorter angular tip segments.
    stations = np.array([0, .14, .30, .48, .65, .80, .90, .96, 1.])
    rebuilt = []
    for name, indices in sorted(petals.items()):
        rows = defaultdict(list)
        for i in indices:
            rows[mesh['vertices'][i]['uv'][1]].append(i)
        ordered = []
        for v, row in sorted(rows.items(), reverse=True):
            row.sort(key=lambda i: mesh['vertices'][i]['uv'][0])
            assert len(row) in (1, 3)
            ordered.append((1 - v, row if len(row) == 3 else row * 3))
        longitudinal = np.array([t for t, _ in ordered])
        vertices = np.array([row for _, row in ordered])
        surface = poses[:, vertices, :]
        simplified = np.empty((len(times), len(stations), 3, 3))
        for fi in range(len(times)):
            for column in range(3):
                for axis in range(3):
                    simplified[fi, :, column, axis] = np.interp(stations, longitudinal, surface[fi, :, column, axis])
        rebuilt.append(simplified)
    # [frame, petal, row, column, xyz]; source Y is already upward.
    data = np.stack(rebuilt, axis=1)
    for frame in data:
        bases = frame[:, 0].mean(axis=(0, 1))
        frame[..., 0] -= bases[0]
        frame[..., 2] -= bases[2]
        frame[..., 2] *= -1  # source-to-world basis used by the boss renderer
        # Ground the root, not the lowest curled tip. Compress below-floor folds
        # smoothly instead of lifting the central root by the lowest tip's depth.
        height = frame[..., 1] - bases[1]
        frame[..., 1] = .5 * (height + np.sqrt(height * height + .16 ** 2))
        frame[..., 1] -= frame[..., 1].min()
    radius = np.sqrt(data[-1, ..., 0] ** 2 + data[-1, ..., 2] ** 2).max()
    data /= radius
    data = data.round(6)
    assert np.min(data[..., 1]) == 0
    assert np.isfinite(data).all()
    vertices_per_petal = len(stations) * 3
    faces = []
    colors = []
    for p in range(32):
        for row in range(len(stations) - 1):
            for col in range(2):
                base = p * vertices_per_petal + row * 3 + col
                face = [base, base + 1, base + 4, base + 3]
                faces.append(face)
                # Face-level lighting, quantized to broad MC-style planes.
                corners = data[-1].reshape(-1, 3)[face]
                n = np.cross(corners[1] - corners[0], corners[3] - corners[0])
                n /= max(np.linalg.norm(n), 1e-8)
                illumination = .77 + .20 * abs(float(n @ np.array([.35, .8, .48])))
                illumination += ((p * 7) % 5 - 2) * .018
                value = max(0, min(255, int(round(illumination * 255 / 10) * 10)))
                colors.append([value, value, value])
    uv = [[col / 2, float(t)] for _ in range(32) for t in stations for col in range(3)]
    runtime = {
        'schema': 1, 'petals': 32, 'opening_ticks': 14,
        'times': ((times - times[0]) / (times[-1] - times[0])).round(6).tolist(),
        'frames': data.reshape(len(times), -1).tolist(),
        'uv': uv, 'quads': faces, 'colors': colors,
    }
    runtime_path = ROOT / 'src/main/resources/assets/elder_bosses/models/effect/malenia_aeonia.json'
    write(runtime_path, runtime)
    # New authored pixel material, not a resized/distributed original texture.
    # Connected veins and clustered color steps remain readable at boss scale.
    palette = np.array([[113, 40, 36], [178, 60, 38], [224, 91, 49], [236, 132, 80], [246, 177, 117], [255, 208, 147]])
    image = Image.new('RGBA', (32, 128))
    for y in range(128):
        t = y / 127
        stop = t * (len(palette) - 1)
        lo = min(len(palette) - 2, int(stop))
        # Three discrete shades per band, no blurred filtering.
        mix = round((stop - lo) * 3) / 3
        base = palette[lo] * (1 - mix) + palette[lo + 1] * mix
        for x in range(32):
            vein = abs(x - 15.5)
            branch = (y + int(vein * 1.3)) % 17
            cluster = ((x // 3) * 13 + (y // 4) * 7) % 11
            shade = 1.0 + (.055 if cluster < 3 else -.045 if cluster > 8 else 0)
            if vein < 1.1:
                shade *= .77
            elif branch < 2 and vein < 14:
                shade *= .86
            elif branch == 2:
                shade *= 1.05
            if x in (0, 31):
                shade *= .87
            rgb = np.clip(np.rint(base * shade), 0, 255).astype(int)
            image.putpixel((x, y), (*rgb, 255))
    texture = ROOT / 'src/main/resources/assets/elder_bosses/textures/effect/malenia_aeonia_petal.png'
    texture.parent.mkdir(parents=True, exist_ok=True)
    image.save(texture)
    # Editable generic meshes, with real positions/UVs and embedded pixel atlas.
    def uid(name): return str(uuid.uuid5(uuid.NAMESPACE_URL, 'elder_bosses/aeonia/' + name))
    elements = []
    for p in range(32):
        points = data[-1, p].reshape(-1, 3) * 16 * 10.89
        local_faces = {}
        for f, quad in enumerate(faces[p * 16:(p + 1) * 16]):
            ids = [str(i - p * vertices_per_petal) for i in quad]
            local_faces[str(f)] = {'vertices': ids, 'uv': {name: [uv[i][0] * 32, uv[i][1] * 128] for name, i in zip(ids, quad)}, 'texture': 0}
        elements.append({'name': f'aeonia_petal_{p + 1:02}', 'type': 'mesh', 'uuid': uid(str(p)),
                         'origin': [0, 0, 0], 'rotation': [0, 0, 0], 'visibility': True,
                         'vertices': {str(i): v.round(5).tolist() for i, v in enumerate(points)}, 'faces': local_faces})
    bb = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False},
          'name': 'Aeonia — source-informed MC remake', 'model_identifier': 'malenia_aeonia',
          'resolution': {'width': 32, 'height': 128}, 'elements': elements,
          'outliner': [{'name': 'aeonia_32_petals', 'uuid': uid('root'), 'origin': [0, 0, 0], 'children': [e['uuid'] for e in elements]}],
          'textures': [{'name': texture.name, 'uuid': uid('texture'), 'id': '0', 'width': 32, 'height': 128,
                        'uv_width': 32, 'uv_height': 128, 'mode': 'bitmap', 'render_mode': 'double_sided',
                        'source': 'data:image/png;base64,' + base64.b64encode(texture.read_bytes()).decode()}]}
    write(WORK / 'blockbench/malenia_aeonia.bbmodel', bb)
    manifest = {'source_mesh': mesh['index'], 'material': mesh['material'], 'source_sha256': source['sha256'],
                'source_vertices': len(mesh['vertices']), 'source_triangles': len(mesh['indices']) // 3,
                'source_petals': 32, 'weighted_bones': 192, 'source_clip': 3019, 'source_seconds': times.tolist(),
                'clip_sha256': hashlib.sha256((WORK / 'animations/source_0003019.animation.json').read_bytes()).hexdigest(),
                'runtime_unique_vertices': 864, 'runtime_quads': len(faces), 'runtime_submitted_vertices': len(faces) * 4,
                'previous_submitted_vertices': 2688, 'runtime_opening_ticks': 14,
                'source_normalization_radius': float(radius),
                'adaptations': ['9 cross-sections per petal; two angular folded planes across its width',
                                'source 5.1-8.5 seconds remapped to existing 14-tick opening',
                                'world Y preserved; root anchored, below-ground folds smoothly compressed; no vertical inversion',
                                'hold open pose until existing lifetime fade; no source wilt or actor movement',
                                'new 32x128 clustered pixel material and quantized plane lighting'],
                'output_sha256': hashlib.sha256(runtime_path.read_bytes()).hexdigest(),
                'texture_sha256': hashlib.sha256(texture.read_bytes()).hexdigest()}
    write(WORK / 'rig/aeonia_remake.json', manifest)
    print('Remade Aeonia:', len(faces), 'quads;', len(data), 'opening poses; radius:', round(float(radius), 3))


if __name__ == '__main__':
    inspect_source() if '--inspect' in sys.argv else remake()
