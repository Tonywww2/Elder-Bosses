package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;
import static com.tonywww.elder_bosses.client.render.mounted.TrialConstructModel.ease;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique.Strike;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Sampled from the synchronized action clock, with no render-frame history or client root motion. */
final class TrialTechniquePose {
    static final class ArmPose {
        float spread = 7, pitch, length = 13;

        void set(float spread, float pitch, float length) {
            this.spread = spread;
            this.pitch = pitch;
            this.length = length;
        }

        void blend(ArmPose other, float amount) {
            set(Mth.lerp(amount, spread, other.spread), Mth.lerp(amount, pitch, other.pitch),
                    Mth.lerp(amount, length, other.length));
        }
    }

    final ArmPose left = new ArmPose(), right = new ArmPose();
    float gait, run, lateral, crouch, rear, neck, nozzle;
    float twist, lean, bank, look, nod;
    boolean dormant;
    private final float time;
    private final int duration;

    private TrialTechniquePose(float tick, int duration) {
        time = tick;
        this.duration = duration;
    }

    TrialTechniquePose(TrialPoseInput actor, float tick) {
        this(tick, MountedPattern.duration(actor.moveKind()));
        Move move = actor.moveKind();
        Strike hit = MountedTechnique.strike(move, 0);
        switch (move) {
            case DORMANT, INTRO, LEASH -> rest(move);
            case RETREAT, TURN, ORBIT, GALLOP, WHEEL -> footwork(move, actor);
            case SLAM, PUNISH, STOMP -> overhead(hit, false);
            case CRUSH -> crush(hit);
            case SPIT -> spray(hit);
            case CHASE, GLIDE, CUTBACK, BREAKOUT, REENTRY, CLOSE_GLIDE, RETURN_CUT, RUSH_THROW -> rush(move, hit);
            case WHIRL -> whirl(hit);
            case SWEEP, BACKSWING, HOOK, COUNTER, WIDE_COUNTER, REVERSE_SWEEP -> arc(move, hit);
            default -> throw new IllegalArgumentException("Unsupported mounted technique " + move);
        }
    }

    private float ramp(int a, int b) {
        return ease(time, a, b);
    }

    private float weight(int begin, int peak, int release, int end) {
        return ramp(begin, peak) - ramp(release, end);
    }

    private void rest(Move move) {
        float slow = Mth.sin(time * 0.11F);
        float folded = switch (move) {
            case INTRO -> 1 - ramp(3, 19);
            case LEASH -> ramp(0, 17);
            default -> 1;
        };
        float prime = move == Move.INTRO ? weight(6, 14, 15, duration) : 0;
        dormant = move == Move.DORMANT || move == Move.INTRO && time < 5;
        crouch = 0.62F * folded;
        lean = 17 * folded - 9 * prime;
        neck = (21 + 2 * slow) * folded - 12 * prime;
        nod = 13 * folded - 19 * prime;
        look = 9 * slow * folded;
        left.set(7 + 25 * prime, 35 * folded + 32 * prime, 13 + 4 * prime);
        right.set(7 + 23 * prime, 35 * folded + 19 * prime, 13 + 4 * prime);
    }

    private void footwork(Move move, TrialPoseInput actor) {
        Vec3 delta = actor.aim().subtract(actor.center()), f = actor.forward();
        boolean turning = move == Move.TURN || move == Move.WHEEL;
        if (turning) {
            f = actor.initialFacing();
            delta = actor.forward();
        }
        float side = delta.x * f.z - delta.z * f.x < 0 ? -1 : 1;
        float step = weight(0, 3, duration - 3, duration);
        boolean back = move == Move.RETREAT;
        gait = time * (back ? -0.8F : move == Move.GALLOP ? 1.12F : 0.82F);
        run = step * (move == Move.TURN ? 0.54F : 1);
        lateral = back || move == Move.GALLOP ? 0 : side;
        float weight = lateral * step;
        bank = -weight * (move == Move.WHEEL ? 17 : 9);
        twist = weight * (turning ? 30 : 11);
        look = weight * (turning ? 18 : -15);
        lean = (back ? -10 : move == Move.GALLOP ? 17 : 6) * step;
        neck = (back ? -9 : 5) * step;
        left.pitch = (back ? 55 : 13) * step - 18 * weight;
        right.pitch = (back ? 55 : 13) * step + 18 * weight;
    }

    private void spray(Strike hit) {
        int a = hit.start(), b = hit.end();
        float load = weight(0, a - 5, a - 4, a);
        float fire = weight(a - 4, a, b, b + 4);
        float settle = weight(b, b + 4, b + 5, duration);
        nozzle = weight(a - 8, a - 3, b, b + 4);
        // The horse dips its neck towards the spray line during release.
        crouch = .38F * load + .22F * settle;
        neck = -33 * load + 4 * fire + 17 * settle;
        lean = -16 * load + 10 * fire + 15 * settle;
        nod = 15 * load - 7 * fire;
        float guard = 22 * load + 17 * fire;
        left.set(7 + guard, 48 * load + 11 * fire, 13);
        right.set(7 + guard, 48 * load + 11 * fire, 13);
    }

    private void rush(Move move, Strike hit) {
        int a = hit.start(), b = hit.end();
        float load = weight(0, a - 6, a - 4, a);
        float drive = weight(a - 6, a, b - 1, b + 6);
        float spring = weight(a - 4, a - 1, a, a + 4);
        float brake = weight(b - 3, b + 1, b + 2, b + 10);
        float settle = weight(b + 3, b + 9, b + 9, duration);
        float travel = ramp(a - 1, b - 1);
        // Match the smoothstep used for the swept path. Lengthen the stride in mid-charge.
        gait = (time - a) * .52F + travel * (b - a) * .53F;
        run = drive * (.55F + 1.8F * travel * (1 - travel));
        crouch = .61F * load + .46F * brake + .12F * settle;
        lean = 14 * load + 24 * drive - 8 * spring - 26 * brake + 9 * settle;
        neck = 16 * load + 8 * drive - 14 * spring - 16 * brake + 11 * settle;
        nod = -lean * .65F + 13 * spring + 9 * brake;
        int side = move == Move.CUTBACK || move == Move.RETURN_CUT || move == Move.REENTRY ? -1 : 1;
        ArmPose outside = side > 0 ? right : left, inside = side > 0 ? left : right;
        if (move == Move.CHASE) {
            // Bring the cleaver across the horse's chest, then brace on the outside foot.
            left.set(7 - 7 * drive, 62 * load + 81 * drive + 27 * brake, 13 + 6 * drive);
            right.set(7 + 28 * load, 34 * load + 81 * drive - 23 * brake, 13 + 6 * drive);
            bank = 8 * brake - 5 * settle;
        } else if (move == Move.GLIDE || move == Move.CUTBACK || move == Move.CLOSE_GLIDE || move == Move.RETURN_CUT) {
            lateral = side * .35F * (1 - 2 * travel);
            bank = side * (14 * drive - 19 * brake);
            twist = side * (-32 * load + (8 - 29 * travel) * drive);
            outside.set(7 + 13 * drive, 79 * load + 71 * drive + 26 * brake, 13 + 5 * drive);
            inside.pitch = -39 * drive + 48 * brake;
        } else {
            bank = side * (12 * load - 14 * drive + 6 * brake);
            twist = side * (32 * load - 21 * drive);
            outside.set(7 + 7 * drive, 57 * load + 82 * drive + 31 * brake, 13 + 7 * drive);
            inside.set(7 + 35 * drive, 62 * load - 30 * drive, 13);
        }
        look = -twist * .75F;
    }

    private void crush(Strike sweep) {
        Strike slam = MountedTechnique.strike(Move.CRUSH, sweep.end());
        int raised = slam.start() - 8;
        if (time >= raised) {
            overhead(slam, true);
            return;
        }
        arc(Move.CRUSH, sweep);
        if (time <= sweep.end()) return;

        // Carry the edge directly up from the crosscut into the two-handed windup.
        TrialTechniquePose lift = new TrialTechniquePose(time, duration);
        lift.overhead(slam, true);
        float w = ramp(sweep.end(), raised);
        twist *= 1 - w;
        bank *= 1 - w;
        look *= 1 - w;
        rear = lift.rear * w;
        crouch = Mth.lerp(w, crouch, lift.crouch);
        lean = Mth.lerp(w, lean, lift.lean);
        neck = Mth.lerp(w, neck, lift.neck);
        nod = Mth.lerp(w, nod, lift.nod);
        left.blend(lift.left, w);
        right.blend(lift.right, w);
    }

    private void overhead(Strike hit, boolean crush) {
        int a = hit.start(), b = hit.end();
        float lift = weight(1, a - 10, a - 6, a);
        float impact = weight(a - 7, a, b + 2, b + 13);
        float sink = weight(a - 3, a + 1, a + 2, b + 5);
        float recoil = weight(a + 1, b + 1, b + 2, b + 8);
        float reset = weight(b + 2, b + 11, b + 12, duration);
        rear = (crush ? .84F : 1) * lift;
        crouch = .42F * weight(0, 4, 4, 10) + (crush ? .51F : .36F) * impact
                + (crush ? .36F : .24F) * sink + .16F * reset;
        lean = -23 * lift + (crush ? 27 : 20) * impact + 7 * sink - 6 * recoil - 6 * reset;
        neck = 22 * lift + 15 * impact + 17 * sink - 8 * recoil - 12 * reset;
        nod = 24 * lift - 11 * impact + 16 * sink - 12 * recoil;
        bank = crush ? 0 : -10 * lift;
        overheadArm(left, hit, impact, reset);
        if (crush) overheadArm(right, hit, impact, reset);
        else right.set(7 + 34 * lift, -46 * lift + 44 * sink + 25 * reset, 13 + 6 * lift);
    }

    private void overheadArm(ArmPose arm, Strike hit, float impact, float reset) {
        // Swing over the head along an arc. A straight blend from the raised position cuts
        // through the shoulder, collapsing the blade for a frame as the vector crosses zero.
        if (time < hit.start()) {
            float wind = ramp(1, hit.start() - 10);
            float pitch = 148 * wind;
            float length = 13 + 17 * wind;
            extend(arm, hit, 1, 5, false);
            arm.set(7 * (1 - wind), Mth.lerp(impact, pitch, arm.pitch),
                    Mth.lerp(impact * impact, length, arm.length));
        } else {
            // Keep the edge planted as saddle and shoulders absorb the impact.
            arm.pitch = 27 * reset;
            extend(arm, hit, impact, 5, false);
        }
    }

    private void arc(Move move, Strike hit) {
        int a = hit.start(), b = hit.end();
        int side = move == Move.BACKSWING || move == Move.WIDE_COUNTER || move == Move.REVERSE_SWEEP ? 1 : -1;
        float load = weight(0, a - 6, a - 4, a);
        float cut = weight(a - 7, a, b, b + 7);
        float snap = weight(a - 2, a + 1, a + 1, b + 2);
        float trail = weight(b, b + 4, b + 5, duration);
        float angle = (float) Math.toDegrees(hit.halfAngle());
        twist = side * (angle * (ramp(1, a - 3) - 2 * ramp(a, b) + ramp(b + 3, duration))
                - 15 * weight(b, b + 3, b + 3, b + 9));
        lean = -7 * load + 9 * cut + 7 * snap + 12 * trail;
        bank = side * (-13 * load + 15 * trail);
        crouch = .18F * load + .16F * cut + .18F * snap;
        neck = 9 * load - 7 * snap + 14 * trail;
        if (move == Move.HOOK) {
            run = weight(6, 10, a - 1, a + 3);
            gait = (time - 8) * .88F;
            lean += 13 * run;
            crouch += .21F * cut;
        } else if (move == Move.WIDE_COUNTER || move == Move.COUNTER || move == Move.REVERSE_SWEEP) {
            gait = time * .91F;
            run = weight(0, 5, a - 6, a - 1) * .68F;
            lateral = side;
            rear = move == Move.WIDE_COUNTER ? .45F * load : 0;
            crouch += move == Move.COUNTER ? .32F * load : 0;
        }
        ArmPose active = side > 0 ? right : left, off = side > 0 ? left : right;
        active.pitch = (move == Move.BACKSWING ? 98 : 40) * load;
        off.set(7 + 27 * snap, 46 * load - 36 * cut + 28 * trail, 13 + 5 * snap);
        extend(active, hit, cut, move == Move.HOOK ? 13 : 20, true);
        look = Mth.clamp(-twist * .65F - side * 17 * load, -63, 63);
        nod = -lean * .5F;
    }

    private void whirl(Strike first) {
        // Preserve rotation across the gaps. Pull the striking arm in while the back faces the player.
        int previous = 5;
        float angle = 0;
        float coil = 0;
        float kick = 0;
        Strike selected = first;
        for (Strike hit = first; hit != null; hit = MountedTechnique.strike(Move.WHIRL, hit.end())) {
            int a = hit.start(), b = hit.end();
            float half = (float) Math.toDegrees(hit.halfAngle());
            float start = 360 * hit.segment() - half;
            twist += (start - angle) * ramp(previous, a) + 2 * half * ramp(a, b);
            previous = b;
            angle = start + 2 * half;
            float strength = weight(a - 6, a, b, b + 5);
            kick += (1 + hit.segment() * .25F) * weight(a - 2, a + 1, a + 2, b + 5);
            if (strength > coil) {
                selected = hit;
                coil = strength;
            }
        }
        twist += (720 - angle) * ramp(previous, duration);
        float energy = weight(0, first.start() - 3, previous, duration);
        float finish = weight(previous - 6, previous, previous + 3, duration);
        crouch = .18F * energy + .23F * finish + .21F * kick;
        neck = 7 * energy + 10 * finish + 8 * kick;
        lean = 3 * energy + 11 * finish + 8 * kick;
        bank = (1 - coil) * energy * 17 * Mth.sin(time * .39F);
        look = 41 * energy - 23 * kick;
        nod = -8 * energy + 9 * kick;
        right.set(7 + 24 * energy, 27 * energy - 51 * coil, 13 + 5 * kick);
        left.pitch = 57 * energy;
        extend(left, selected, coil, 20 + (selected.segment() == 1 ? 4 : 0) - finish * 7, true);
    }

    /** Solve the strike direction from the tilted shoulder to a world-height contact. */
    private void extend(ArmPose arm, Strike hit, float amount, float targetY, boolean radial) {
        if (amount <= 0) return;
        double pitch = lean * Mth.DEG_TO_RAD;
        double forward = hit.reach() * 16 / SCALE;
        if (radial) {
            double radius = hit.radius() * 16 / SCALE;
            forward = Math.sqrt(radius * radius - 121);
            twist -= Math.toDegrees(Math.asin(11 / radius)) * (arm == left ? -amount : amount);
        }
        double down = 36 - 7 * crouch + 1.2 * run * Mth.sin(2 * gait) + 4 * Math.cos(pitch) - targetY;
        double advance = forward - 4 * Math.sin(pitch);
        // Retract along the contact path. Blending angle and length separately drags the fist below the floor.
        double rest = (arm.pitch - lean) * Mth.DEG_TO_RAD;
        down = Mth.lerp(amount, (arm.length + 6.5) * Math.cos(rest), down);
        advance = Mth.lerp(amount, (arm.length + 6.5) * Math.sin(rest), advance);
        float aim = lean + (float) Math.toDegrees(Math.atan2(advance, down));
        float length = (float) Math.hypot(advance, down) - 6.5F;
        arm.set(arm.spread * (1 - amount), aim, length);
    }
}
