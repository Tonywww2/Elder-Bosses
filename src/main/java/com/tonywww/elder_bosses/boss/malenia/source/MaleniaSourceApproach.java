package com.tonywww.elder_bosses.boss.malenia.source;

import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** MC target-relative approaches; native paths and body TRS remain unchanged. */
public final class MaleniaSourceApproach {
    public static final double MOVEMENT_SPEED_MULTIPLIER=1.25;
    public static final double MAX_TRAVEL_MULTIPLIER=1.50;

    public static double travelMultiplier(MaleniaActionId action) {return isGapCloser(action)?MAX_TRAVEL_MULTIPLIER:1;}

    public static boolean isGapCloser(MaleniaActionId action) {
        return switch(action) {
            case RUNNING_SLASH, THRUST, GRAB_IMPALE, WATERFOWL_DANCE,
                    SCARLET_AEONIA, SCARLET_PLUNGE, FLYING_SLASH, SCARLET_PHANTOMS -> true;
            default -> false;
        };
    }

    /** Speed up the shared pose/path/contact clock, preserving the travel endpoint. */
    public static double playbackSpeed(MaleniaActionId action) {
        return isGapCloser(action) || action==MaleniaActionId.RETREAT_SLASH ? MOVEMENT_SPEED_MULTIPLIER : 1;
    }

    public static final double WATERFOWL_TRAVEL_MULTIPLIER=2;
    public static final double TARGET_PASS_DISTANCE=1.0;
    private static final double WATERFOWL_MIN_NATIVE_TRAVEL=4;
    public record Window(long start, long arrival, long end) {
        public boolean overlaps(long from, long to) {return to>start && from<end;}
    }

    /** Follow the current target until the descent begins, then retain that point through the dive. */
    public static final class AerialLock {
        private final long lockMicros;
        private Vec3 point;
        private boolean committed;

        public AerialLock(Window window, Vec3 fallback) {
            lockMicros=window.start();
            point=Objects.requireNonNull(fallback);
        }

        public void update(long sourceMicros, Vec3 target) {
            if(committed)return;
            if(target!=null)point=target;
            committed=sourceMicros>=lockMicros;
        }

        public Vec3 point() {return point;}
        public boolean committed() {return committed;}
    }

    /** One stopping point per rush; only the next attack section may choose another. */
    public static List<Long> rushStarts(MaleniaActionId action, MaleniaSourceBank.Clip clip) {
        // Aeonia already lands at its fixed, telegraphed ground point.
        if (!isGapCloser(action) || action == MaleniaActionId.SCARLET_AEONIA) return List.of();
        var approaches = windows(action, clip);
        if (!approaches.isEmpty() && action!=MaleniaActionId.FLYING_SLASH)
            return approaches.stream().map(Window::start).toList();
        var contacts = clip.events().stream().filter(e -> e.type() == 1 && e.attack() != null
                && e.start() < clip.duration()).sorted(Comparator.comparingDouble(MaleniaSourceBank.Event::start)).toList();
        var starts = new ArrayList<Long>();
        starts.add(approaches.isEmpty()?0L:approaches.get(0).start());
        double end = -1;
        for (var contact : contacts) {
            if (end >= 0 && contact.start() - end > 0.25) starts.add(micros(end));
            end = Math.max(end, contact.end());
        }
        return List.copyOf(starts);
    }

    /** Limit actual body travel, including Master translation, without changing vertical motion or hit volumes. */
    public static final class RushLimit {
        private final Vec3 origin;
        private final Vec3 direction;
        private final double distance;
        private boolean reached;

        public RushLimit(Vec3 origin, Vec3 target, float facingYaw) {
            this.origin = origin;
            Vec3 offset = target.subtract(origin).multiply(1, 0, 1);
            double length = offset.length();
            double yaw = Math.toRadians(facingYaw);
            direction = length > 1e-6 ? offset.scale(1 / length) : new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            distance = length + TARGET_PASS_DISTANCE;
        }

        /** Same stopping plane for the preview, without advancing the collision latch. */
        public double remaining(Vec3 position) {
            return reached ? 0 : Math.max(0, distance - position.subtract(origin).dot(direction));
        }

        public Vec3 limit(Vec3 position, Vec3 movement) {
            if (reached) return new Vec3(0, movement.y, 0);
            double advance = movement.dot(direction);
            double remaining = distance - position.subtract(origin).dot(direction);
            // Entity collision and the per-tick step cap may shorten the move.
            // Latch only after the actual position reaches the boundary.
            if (remaining <= 1e-6) {
                reached = true;
                return new Vec3(0, movement.y, 0);
            }
            if (advance > 1e-6 && advance >= remaining) {
                double fraction = Mth.clamp(remaining / advance, 0, 1);
                return new Vec3(movement.x * fraction, movement.y, movement.z * fraction);
            }
            return movement;
        }
    }

    public static List<Window> windows(MaleniaActionId action, MaleniaSourceBank.Clip clip) {
        if(action==MaleniaActionId.FLYING_SLASH && clip.id()!=3032)
            return List.of(aerialDescentWindow(clip));
        if(action==MaleniaActionId.GRAB_IMPALE && clip.id()==3015)
            return List.of(new Window(0,1_300_000,1_700_000));
        if(action==MaleniaActionId.RUNNING_SLASH) {
            var contact=clip.events().stream().filter(e->e.type()==1)
                    .min(Comparator.comparingDouble(MaleniaSourceBank.Event::start)).orElseThrow();
            return List.of(new Window(0,micros(contact.start()),micros(contact.end())));
        }
        if(action!=MaleniaActionId.WATERFOWL_DANCE)return List.of();
        var contacts=clip.events().stream().filter(e->e.type()==1 && e.attack()!=null
                && e.attack().get("hit0_Radius").getAsDouble()>2 && e.stateInfo()!=312
                && (e.stateInfo()!=355 || clip.id()==3010)
                && (e.stateInfo()!=356 || clip.id()==3038))
                .sorted(Comparator.comparingDouble(MaleniaSourceBank.Event::start)).toList();
        var result=new ArrayList<Window>();
        for(var event:contacts) {
            long arrival=micros(event.start()),end=micros(event.end());
            // A flurry has several adjacent contact windows. Keep one lock and
            // continuous path through it; relock only after a real pause.
            if(!result.isEmpty() && arrival-result.get(result.size()-1).end()<=500_000) {
                var old=result.remove(result.size()-1);
                result.add(new Window(old.start(),Math.max(old.arrival(),arrival),Math.max(old.end(),end)));
            } else {
                long start=Math.max(result.isEmpty()?0:result.get(result.size()-1).end(),arrival-350_000);
                result.add(new Window(Math.min(start,arrival-1),arrival,end));
            }
        }
        return List.copyOf(result);
    }

    private static Window aerialDescentWindow(MaleniaSourceBank.Clip clip) {
        var contact=clip.events().stream().filter(e->e.type()==1 && e.attack()!=null && e.start()<clip.duration())
                .min(Comparator.comparingDouble(MaleniaSourceBank.Event::start)).orElseThrow();
        long arrival=micros(contact.start()),peak=0;
        double highest=Double.NEGATIVE_INFINITY;
        var pose=MaleniaSourceBank.instance().pose(clip.id());
        for(int frame=0;frame/30.0<contact.start();frame++) {
            long time=micros(frame/30.0);
            double height=pose.masterTranslationDelta(time).y()+clip.motion().sample(time).y();
            if(height>highest+1e-5) {highest=height;peak=time;}
        }
        // Standalone airborne variants first blend into their source height over0.3s.
        long start=Math.min(Math.max(300_000,peak),Math.max(0,arrival-33_333));
        return new Window(start,arrival,micros(contact.end()));
    }

    private static long micros(double seconds) {return Math.round(seconds*1_000_000);}

    private final Window window;
    private final MaleniaSourceMotion motion;
    private final Vec3 origin;
    private final Vec3 direction;
    private final double distance;
    private final double nativeX,nativeZ,nativeLength;
    private double progress;

    public MaleniaSourceApproach(Window window, MaleniaSourceMotion motion, Vec3 origin,
                                  Vec3 target, double range, double spacing) {
        this(window,motion,origin,target,range,spacing,1,0,Vec3.ZERO);
    }

    public static MaleniaSourceApproach waterfowl(Window window, MaleniaSourceMotion motion, Vec3 origin,
                                                  Vec3 target, double range, float facingYaw) {
        double yaw=Math.toRadians(facingYaw);
        return new MaleniaSourceApproach(window,motion,origin,target,range,-TARGET_PASS_DISTANCE,
                WATERFOWL_TRAVEL_MULTIPLIER,WATERFOWL_MIN_NATIVE_TRAVEL,new Vec3(-Math.sin(yaw),0,Math.cos(yaw)));
    }

    private MaleniaSourceApproach(Window window, MaleniaSourceMotion motion, Vec3 origin,
                                   Vec3 target, double range, double spacing, double travelMultiplier,
                                   double minimumNativeTravel, Vec3 fallbackDirection) {
        this.window=window;this.motion=motion;this.origin=origin;
        var offset=target.subtract(origin).multiply(1,0,1);
        double targetDistance=offset.length();
        direction=targetDistance>1e-6?offset.scale(1/targetDistance):fallbackDirection;
        var first=motion.sample(window.start());var last=motion.sample(window.arrival());
        nativeX=last.x()-first.x();nativeZ=last.z()-first.z();
        nativeLength=Math.hypot(nativeX,nativeZ);
        // The MC finisher also needs a chase budget even when its native root
        // is nearly stationary. Timing/pose still come from that native window.
        distance=Math.min(Math.max(nativeLength,minimumNativeTravel)*range*travelMultiplier,
                Math.max(0,targetDistance-spacing));
    }

    public float yaw(float fallback) {
        return direction.lengthSqr()<1e-6?fallback:(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
    }

    public Vec3 destination() {return origin.add(direction.scale(distance));}

    /** Absolute root position lets collision/step caps catch up without teleporting. */
    public Vec3 position(long sourceMicros) {
        var first=motion.sample(window.start());var now=motion.sample(sourceMicros);
        double amount=sourceMicros>=window.arrival()?1:
                nativeLength<1e-6?(sourceMicros-window.start())/(double)(window.arrival()-window.start()):
                ((now.x()-first.x())*nativeX+(now.z()-first.z())*nativeZ)/(nativeLength*nativeLength);
        progress=Math.max(progress,Mth.clamp(amount,0,1));
        return origin.add(direction.scale(distance*progress));
    }
}
