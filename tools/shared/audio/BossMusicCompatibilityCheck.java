import com.tonywww.elder_bosses.client.audio.ClientBossMusic;
import java.lang.reflect.Field;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Real vanilla sound objects; no Minecraft instance, audio device, world or player config. */
public final class BossMusicCompatibilityCheck {
    private static int checks;
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static final class Probe extends AbstractTickableSoundInstance {
        private int resolutions;
        Probe(SoundSource source) {
            // Vanilla's intentional silence entry can be resolved without a sound manager or audio device.
            super(SoundEvent.createVariableRangeEvent(SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION), source, RandomSource.create());
            volume=1; pitch=1;
        }
        @Override public WeighedSoundEvents resolve(SoundManager manager) {
            resolutions++;
            return super.resolve(manager);
        }
        @Override public void tick() {}
    }

    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        var bootstrap=net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrap.setAccessible(true); bootstrap.setBoolean(null,true);
        Class<?> loopType=Class.forName(ClientBossMusic.class.getName()+"$Loop");
        var constructor=loopType.getDeclaredConstructor(SoundEvent.class,float.class,int.class);
        constructor.setAccessible(true);
        SoundInstance loop=(SoundInstance)constructor.newInstance(
                SoundEvent.createVariableRangeEvent(SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION),1.0F,40);
        Field playing=ClientBossMusic.class.getDeclaredField("playing");
        Field fading=ClientBossMusic.class.getDeclaredField("fading");
        playing.setAccessible(true); fading.setAccessible(true);
        Object oldPlaying=playing.get(null),oldFading=fading.get(null);
        try {
            playing.set(null,null); fading.set(null,null);
            var idle=new Probe(SoundSource.MUSIC);
            check(ClientBossMusic.filterBackgroundMusic(idle,idle,null)==idle && idle.resolutions==0,
                    "Background music changed without an active boss track");

            playing.set(null,loop);
            var original=new Probe(SoundSource.MUSIC);
            boolean reproduced=false;
            try { original.getVolume(); } catch (NullPointerException expected) { reproduced=true; }
            check(reproduced,"Regression fixture must reproduce Midnight's unresolved-volume crash");
            check(ClientBossMusic.filterBackgroundMusic(original,original,null)==null,
                    "Boss music no longer suppresses competing music");
            check(original.getSound()!=null && Float.isFinite(original.getVolume()) && Float.isFinite(original.getPitch()),
                    "Cancelled music still crashes its owning controller");
            check(original.resolutions==1,"The same instance was resolved more than once");
            ClientBossMusic.filterBackgroundMusic(original,original,null);
            check(original.resolutions==1,"Repeated cancellation resampled an already resolved sound");

            var replacedOriginal=new Probe(SoundSource.MUSIC);
            var replacement=new Probe(SoundSource.MUSIC);
            check(ClientBossMusic.filterBackgroundMusic(replacement,replacedOriginal,null)==null,
                    "Replaced background music was not suppressed");
            check(replacedOriginal.resolutions==1 && replacement.resolutions==1
                            && Float.isFinite(replacedOriginal.getVolume()) && Float.isFinite(replacement.getVolume()),
                    "Original or replaced sound was left uninitialized");

            var effect=new Probe(SoundSource.HOSTILE);
            check(ClientBossMusic.filterBackgroundMusic(effect,effect,null)==effect && effect.resolutions==0,
                    "Boss skill sounds were changed by music suppression");
            check(ClientBossMusic.filterBackgroundMusic(loop,loop,null)==loop && loop.getSound()==null,
                    "The boss music itself was cancelled or resolved early");
            var alreadyCancelled=new Probe(SoundSource.MUSIC);
            check(ClientBossMusic.filterBackgroundMusic(null,alreadyCancelled,null)==null && alreadyCancelled.resolutions==0,
                    "Another handler's cancellation was changed");

            playing.set(null,null); fading.set(null,loop);
            var crossfade=new Probe(SoundSource.MUSIC);
            check(ClientBossMusic.filterBackgroundMusic(crossfade,crossfade,null)==null
                            && Float.isFinite(crossfade.getVolume()),"Crossfade retained the unresolved-sound crash");
            var finish=loopType.getDeclaredMethod("finish"); finish.setAccessible(true); finish.invoke(loop);
            var resumed=new Probe(SoundSource.MUSIC);
            check(ClientBossMusic.filterBackgroundMusic(resumed,resumed,null)==resumed && resumed.resolutions==0,
                    "Finished boss music continued to suppress background music");
        } finally {
            playing.set(null,oldPlaying); fading.set(null,oldFading);
        }
        System.out.println("Boss music cancellation / unresolved-volume regression checks passed: "+checks+"; no audio device or world opened.");
    }
}
