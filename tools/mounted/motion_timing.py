"""Map the mounted encounter clock to c5020 poses for offline retargeting.

Each anchor is (MC tick, TAE reference frame at 30 Hz). The clip number is
the resolved HKX ID in analysis/tae_bindings.csv. Convert reference frames
to sample indices using the clip's own rate in analysis/animations.csv.
Only pose time is remapped here. The live attack paths, hits, actor visibility
and the flying cleaver remain on their respective MC clocks.
"""

_Track = tuple[int, tuple[tuple[int, int], ...]]

# Verified bindings include the waiting alias 30010 -> 20 and entrance
# 20010 -> 3024. Only two strides of the long approach fit the stationary intro.
_TRACKS: dict[str, _Track] = {
    "IDLE": (20, ((0, 0), (67, 100))),
    "DORMANT": (20, ((0, 0), (67, 100))),
    "INTRO": (3024, ((0, 0), (15, 21), (24, 40))),
    "APPROACH": (2000, ((0, 0), (27, 40))),

    # MC-specific footwork. Reuse the gait, reversing its phase for a backstep.
    # 5000 has a quarter turn of extracted yaw. Java supplies the actual turn.
    "ORBIT": (2000, ((0, 0), (20, 40))),
    "RETREAT": (2000, ((0, 40), (15, 0))),
    "TURN": (5000, ((0, 0), (10, 40))),
    # Match the repeated 20010056 checks in 3024. The server supplies both
    # travel and yaw, including 3026's half-turn around the planted foreleg.
    "GALLOP": (3024, ((0, 0), (10, 47), (36, 182), (48, 240))),
    "WHEEL": (3026, ((0, 0), (15, 40), (30, 80))),

    # Pin the source attack windows to MountedTechnique. The first four
    # ticks of contact in 3003 are the crosscut, the second four the slam.
    "SWEEP": (3000, ((0, 0), (17, 30), (21, 37), (36, 88))),
    "BACKSWING": (3001, ((0, 0), (15, 39), (19, 43), (34, 90))),
    "CHASE": (3002, ((0, 0), (18, 42), (27, 48), (42, 64))),
    "SLAM": (3006, ((0, 0), (25, 41), (29, 44), (53, 106))),
    "CRUSH": (3003, ((0, 0), (14, 23), (18, 30), (32, 74), (36, 80), (60, 143))),
    "COUNTER": (3007, ((0, 0), (15, 27), (19, 32), (32, 79))),
    "WIDE_COUNTER": (3008, ((0, 0), (27, 61), (31, 67), (44, 135))),
    "GLIDE": (3004, ((0, 0), (21, 40), (33, 44), (50, 88))),
    "CUTBACK": (3005, ((0, 0), (17, 45), (29, 51), (46, 72))),
    "HOOK": (3009, ((0, 0), (18, 33), (22, 51), (36, 88))),
    "SPIT": (3013, ((0, 0), (22, 36), (28, 49), (42, 113))),
    # Split the two cuts at the start of 3023's second root-motion window.
    "BREAKOUT": (3023, ((0, 0), (18, 26), (30, 32), (48, 52))),
    "REENTRY": (3023, ((0, 52), (18, 92), (30, 97), (48, 117))),
    "WHIRL": (3027, ((0, 0), (27, 56), (31, 60), (43, 76), (47, 80),
                     (60, 115), (64, 121), (87, 189))),

    # The forward cast has a left-blade hit (A220), then a forehoof burst
    # (B235, d40). 3016 only has the latter: A230 has no active hit spheres.
    "RUSH_THROW": (3011, ((0, 0), (18, 29), (20, 32), (35, 55), (43, 61),
                          (47, 65), (54, 71), (70, 103))),
    "STOMP": (3016, ((0, 0), (8, 9), (15, 25), (21, 36), (23, 38), (27, 42), (48, 80))),
    "REVERSE_SWEEP": (3017, ((0, 0), (25, 51), (29, 57), (34, 72), (39, 96), (48, 135))),
    "CLOSE_GLIDE": (3018, ((0, 0), (17, 33), (19, 35), (27, 37), (33, 49), (44, 81))),
    # End at a gallop after A160. The full runout would carry the steed
    # nearly 48 source units, beyond this follow-up's movement window.
    "RETURN_CUT": (3019, ((0, 0), (16, 29), (28, 35), (48, 72))),
    "PUNISH": (3025, ((0, 0), (18, 29), (20, 31), (22, 33), (31, 59), (44, 90))),

    # 3012 changes the visible model groups at frames 56 and 92. Fit the
    # intervening arc to RelayPath's release, arrival, reversal and catch.
    "RELAY": (3012, ((0, 0), (22, 56), (42, 71), (54, 75), (74, 92), (94, 124))),
    # 3028 fires B700 once. The second and third waves do not restart the lift.
    "PULSE": (3028, ((0, 0), (44, 92), (92, 195), (110, 258), (126, 311), (150, 350))),
    # B600 at f34 launches the spiral. Align its release effect (650206
    # at f70) to the first ground flame. MC supplies the inward wave's gap.
    "UNDERTOW": (3014, ((0, 0), (32, 34), (52, 70), (100, 136), (124, 177))),
    "FAN": (3015, ((0, 0), (24, 20), (60, 45), (84, 75))),
    # 3035 imports 1003000. Use 1003000's own A900 window (31..68) since
    # the imported TAE end at 85 exceeds the pose's last frame, 78.
    "MOUNT_A": (1003000, ((0, 0), (12, 31), (24, 68), (26, 78))),
    "MOUNT_B": (1003000, ((0, 0), (11, 31), (24, 68), (25, 78))),
    # Probable normal death. FXR 202/213 precede the opacity fade at 83..100.
    "DEFEATED": (10000, ((0, 0), (42, 83), (64, 100), (70, 140))),
}

# The attack windows and branch signals are evidence from c5020.tae.
# Crossfade lengths and the choice of one damaging roll per pass are MC edits.
_LEAP: _Track = (3031, ((0, 0), (12, 21), (28, 48), (32, 52), (34, 56), (37, 62)))
_ROLL: _Track = (3032, ((32, 0), (40, 31), (44, 37), (53, 56), (59, 71), (64, 78)))
_REVERSE: _Track = (3034, ((59, 24), (68, 48), (72, 54), (73, 55), (79, 62)))
# The unretimed steed is still below the floor at f134. Bring the vault and
# saddle recovery forward so f169 lands as the proxy rejoins the rider.
_RETURN: _Track = (3033, ((73, 0), (92, 65), (97, 78), (103, 93), (106, 99),
                          (109, 130), (114, 169), (136, 186)))

_SKIP = 92 - 64
DURATIONS: dict[str, int] = {move: keys[-1][0] for move, (_, keys) in _TRACKS.items()}
DURATIONS["SPLIT"] = _RETURN[1][-1][0]
DURATIONS["SHORT_SPLIT"] = DURATIONS["SPLIT"] - _SKIP


def _frame(track: _Track, tick: float) -> float:
    """Monotone cubic interpolation keeps contact anchors exact without speed jumps."""
    keys = track[1]
    if tick <= keys[0][0]:
        return float(keys[0][1])
    if tick >= keys[-1][0]:
        return float(keys[-1][1])

    def speed(i: int) -> float:
        t, f = keys[i]
        end, last = keys[i + 1]
        return (last - f) / (end - t)

    def slope(i: int) -> float:
        if i == 0 or i == len(keys) - 1:
            return speed(i if i == 0 else i - 1)
        left, right = speed(i - 1), speed(i)
        return 2 * left * right / (left + right) if left * right > 0 else 0.0

    i = next(j for j in range(len(keys) - 1) if tick <= keys[j + 1][0])
    t, f = keys[i]
    span = keys[i + 1][0] - t
    u = (tick - t) / span
    return (f + (keys[i + 1][1] - f) * u*u*(3 - 2*u)
            + span * u*(1 - u) * ((1 - u)*slope(i) - u*slope(i + 1)))


def plan(move: str, tick: float) -> list[tuple[int, float, float]]:
    """Return (HKX ID, 30 Hz frame, weight) samples for an unmodified local tick.

    The caller wraps looping moves. Unmapped states keep the game's existing pose.
    MOUNT_A and MOUNT_B start at local tick zero, phases 38 and 67 respectively.
    """
    if move in _TRACKS:
        track = _TRACKS[move]
        return [(track[0], _frame(track, tick), 1.0)]
    if move not in ("SPLIT", "SHORT_SPLIT"):
        return []

    # The server may shorten the long chain on tick 59. Both tracks must
    # agree until then. Fade directly to the shared phase-92 return on the
    # short branch, without ever sampling the reverse or jumping at tick 64.
    if tick <= 59:
        first, second, begin, end = _LEAP, _ROLL, 32, 37
    elif move == "SHORT_SPLIT":
        first, second, begin, end = _ROLL, _RETURN, 59, 64
    elif tick <= 73:
        first, second, begin, end = _ROLL, _REVERSE, 59, 64
    else:
        first, second, begin, end = _REVERSE, _RETURN, 73, 79

    incoming = tick + _SKIP if move == "SHORT_SPLIT" and second is _RETURN else tick
    if tick <= begin:
        return [(first[0], _frame(first, tick), 1.0)]
    if tick >= end:
        return [(second[0], _frame(second, incoming), 1.0)]
    u = (tick - begin) / (end - begin)
    weight = u*u*(3 - 2*u)
    return [(first[0], _frame(first, tick), 1 - weight),
            (second[0], _frame(second, incoming), weight)]
