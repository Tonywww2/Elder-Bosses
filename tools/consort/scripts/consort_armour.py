"""Final rest-space tailoring. Hand-pixelled UV islands start at V=328."""

import math


def face(u, v, w, h, mirror=False):
    return dict(uv=[u+w if mirror else u, v], uv_size=[-w if mirror else w, h])


def mantle(meshes):
    # Same spine parent for all three groups. Match the fall of the centre
    # piece along every fold, compensating for yaw in the ZYX rotation.
    def panel(x, z, width, length, yaw, flare, u, v=328):
        pitch = math.degrees(math.atan(math.tan(math.radians(8))/math.cos(math.radians(yaw))))
        roll = math.degrees(math.atan(math.tan(math.radians(pitch))*math.sin(math.radians(yaw))))
        edge = face(106, 328, 1, length)
        return dict(origin=[x-width/2, 60-length, round(z-.55, 3)], size=[width, length, 1.1],
                    pivot=[x, 60, z], rotation=[round(pitch, 4), yaw, round(roll-flare, 4)],
                    uv=dict(south=face(u, v, width, length, x < 0),
                            north=face(32, 328, width, length, x > 0), east=edge, west=edge,
                            up=face(54, 331, -width, -1), down=face(54, 384, -width, -1)))

    meshes['mesh_old_cape']['cubes'] = [panel(0, 3.55, 22, 56, 0, 0, 4)]
    folds, hem = [], []
    for s in (-1, 1):
        folds.append(panel(s*11.7, 4.24, 5, 54, -30*s, .55*s, 60))
        folds.append(panel(s*15.0, 4.13, 4, 51, 32*s, 1.25*s, 70))
        hem.append(panel(s*17.55, 3.94, 4, 48, -24*s, 1.95*s, 80))
    meshes['mesh_old_cape_middle']['cubes'] = folds
    meshes['mesh_old_cape_end']['cubes'] = hem


def widen(cubes, centre, scale):
    for c in cubes:
        for key in ('origin', 'pivot'):
            if key in c:
                c[key][0] = round(centre + (c[key][0]-centre)*scale, 7)
        c['size'][0] = round(c['size'][0]*scale, 7)


def finish_armour(meshes):
    mantle(meshes)
    head = meshes['mesh_old_head']['cubes']
    # Recess the eye band under the brow, keeping the nose guard proud.
    head[2].update(origin=[-4.5, 68.75, -13.78], size=[9, 1.88, 2.1])
    head[2]['uv']['north'] = face(120, 328, 9, 2)
    head[7]['origin'][2] = -13.93
    head[7]['size'][2] = 2.0
    head[7]['uv']['north'] = face(144, 328, 2, 6)
    head[8]['uv']['north'] = face(152, 328, 5, 3)
    head[3]['uv']['north'] = face(164, 328, 10, 5)
    for offset in (0, 10):
        brow = head[11+offset]
        brow['origin'][2] = -14.08
        brow['uv']['north'] = face(136, 328, 5, 2, offset == 10)
        cheek = head[13+offset]
        cheek['origin'][1] -= .95
        cheek['pivot'][1] -= .95
        cheek['origin'][2] += .15
        head[16+offset]['size'][1] = 6.9

    # Broader roots with an elevated red crest behind the diadem.
    for i in range(1, 13):
        root, tip = meshes[f'mesh_old_mane_lock_{i:02d}']['cubes']
        for c in (root, tip):
            widen([c], c['pivot'][0], 1.2)
    # Leave a saddle at the centre so the second-phase face and halo
    # remain visible when the heads move together.
    for x, y, z, angle, height in [(0, 74, -6, 0, 5), (-4, 73, -5, -25, 8),
                                   (4, 73, -5, 25, 8), (-5, 71, -6, -46, 7), (5, 71, -6, 46, 7)]:
        main = face(184, 328, 5, height, x < 0)
        side = face(192, 328, 4, height)
        head.append(dict(origin=[x-2.5, y, z-2], size=[5, height, 4], pivot=[x, y, z],
                         rotation=[-30, 0, angle], uv=dict(north=main, south=main, east=side, west=side,
                         up=face(205, 332, -5, -4), down=face(205, 332, -5, -4))))

    # Close the gap in the mane behind the crown when the head bows.
    lock, side = face(184, 328, 5, 8), face(192, 328, 4, 8)
    head.append(dict(origin=[-3.0, 69, -1.9], size=[6, 5.3, 4], pivot=[0, 70, 0],
                     rotation=[-13, 0, 0], uv=dict(north=lock, south=lock, east=side, west=side,
                     up=face(205, 332, -5, -4), down=face(205, 332, -5, -4))))

    for offset in (0, 10):
        meshes[f'mesh_fit_chest_{3+offset:02d}_00']['cubes'][0]['uv']['north'] = face(232, 328, 10, 9, offset==10)
        meshes[f'mesh_fit_chest_{4+offset:02d}_00']['cubes'][0]['uv']['north'] = face(248, 328, 2, 9)
        meshes[f'mesh_fit_chest_{5+offset:02d}_00']['cubes'][0]['uv']['north'] = face(248, 328, 2, 9)
    for ci, uv in ((22, face(256,328,7,5)), (23, face(268,328,4,4)), (24, face(276,328,2,2))):
        meshes[f'mesh_fit_chest_{ci}_00']['cubes'][0]['uv']['north'] = uv

    for s in ('l', 'r'):
        shoulder = meshes['mesh_old_upper_arm_'+s]
        widen(shoulder['cubes'][1:], shoulder['pivot'][0], 1.21)
        # A stepped, gold-bound pauldron seats on the actual upper arm.
        arm = shoulder['cubes'][0]
        x, y, z = arm['pivot']
        for i, (offset, w, height) in enumerate(((-1.85, 10.2, 4.8), (2.48, 8.6, 2.32))):
            trim = face(210, 328+4*i, 9, 5-2*i)
            cap = face(219, 349, -9, -9)
            shoulder['cubes'].append(dict(origin=[x-w/2, y+offset, z-w/2], size=[w, height, w],
                                          pivot=arm['pivot'], rotation=arm['rotation'],
                                          uv=dict(north=trim, south=trim, east=trim, west=trim, up=cap, down=cap)))
        for part in ('foot_', 'toe_'):
            boot = meshes['mesh_old_'+part+s]
            widen(boot['cubes'], boot['pivot'][0], 1.25)
        shin = meshes['mesh_old_shin_'+s]['cubes']
        shin[1]['uv']['north'] = face(144, 344, 9, 9)
        shin[2]['uv']['north'] = face(160, 344, 5, 6)
        # The two leg cores have opposite yaw. Keep the buckle at the back
        # and give the seams and overlapping straps their own side faces.
        left = s == 'l'
        back, front = ('east', 'west') if left else ('west', 'east')
        shin[3]['uv'] = {
            back: face(120 if left else 136, 344 if left else 364, 10, 17, not left),
            'south': face(148, 364, 9, 17, not left),
            'north': face(159, 364, 9, 17, not left),
            front: face(170, 364, 10, 17, not left),
        }
        for k in ('up', 'down'):
            shin[3]['uv'][k] = face(129, 374, -9, -10)
