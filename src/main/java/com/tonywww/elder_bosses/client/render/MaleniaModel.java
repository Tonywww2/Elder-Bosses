package com.tonywww.elder_bosses.client.render;

import com.tonywww.elder_bosses.boss.malenia.MaleniaEntity;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaCombatState;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.client.PlatformMaleniaGeoModel;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import software.bernie.geckolib.cache.object.GeoBone;

/** Source channels own the pose; Minecraft owns the extracted actor path. */
public final class MaleniaModel extends PlatformMaleniaGeoModel {
    /** Mesh scale only; server attack volumes and actor paths keep their existing world scale. */
    public static final float RENDER_SCALE = com.tonywww.elder_bosses.boss.malenia.source.MaleniaSpatial.SCALE * 0.75F;
    private static final ResourceLocation MODEL=PlatformResourceLocation.id("geo/malenia/malenia.geo.json");
    private static final ResourceLocation SECOND=PlatformResourceLocation.id("geo/malenia/malenia_phase_two.geo.json");
    private static final ResourceLocation TEXTURE=PlatformResourceLocation.id("textures/entity/malenia/malenia.png");
    private static final ResourceLocation SECOND_TEXTURE=PlatformResourceLocation.id("textures/entity/malenia/malenia_phase_two.png");
    private static final ResourceLocation LOCOMOTION=PlatformResourceLocation.id("animations/malenia/source/locomotion.animation.json");
    private int projectionClip=-1;
    public void projectionClip(int clip) {projectionClip=clip;}
    public static ResourceLocation sourceAnimation(int clip) {
        return PlatformResourceLocation.id("animations/malenia/source/source_"+String.format(java.util.Locale.ROOT,"%07d",clip)+".animation.json");
    }
    private static boolean second(MaleniaEntity entity) {
        return entity!=null && (entity.activePhase()==MaleniaPhase.PHASE_TWO
                || entity.combatState()==MaleniaCombatState.TRANSITION && entity.stateTicks()>=71);
    }
    @Override public ResourceLocation getModelResource(MaleniaEntity entity) {return second(entity)?SECOND:MODEL;}
    @Override public ResourceLocation getTextureResource(MaleniaEntity entity) {return second(entity)?SECOND_TEXTURE:TEXTURE;}
    @Override public ResourceLocation getAnimationResource(MaleniaEntity entity) {
        if(projectionClip>=0)return sourceAnimation(projectionClip);
        String clip=entity==null?"":entity.animationClip();
        return clip.startsWith("source_")?sourceAnimation(Integer.parseInt(clip.substring(7))):LOCOMOTION;
    }
    @Override protected void afterAnimations(MaleniaEntity entity) {
        String name=entity.animationClip();
        String path=name.startsWith("source_")?"animations/malenia/source/"+name+".animation.json":"animations/malenia/source/locomotion.animation.json";
        var clip=CompactModelPoses.clip(path,"animation.malenia."+name);
        double ticks=entity.hasSynchronizedAnimation()?Math.min(entity.animationTime(),Math.max(0,clip.duration()*20-.001))
                :entity.locomotionTime()>=0?entity.locomotionTime():entity.animationFrameTime();
        CompactModelPoses.apply(getAnimationProcessor().getRegisteredBones(),clip,ticks,!entity.hasSynchronizedAnimation());

        for(String marker:List.of("blade_root","blade_tip","chest"))getBone(marker).ifPresent(b->b.setTrackingMatrices(true));
        if(entity.activeSourceAction()) {
            getBone("frame_000").ifPresent(MaleniaModel::normalizeMaster);
        }
        // Visible wings use the rot shader. Native curves own the full pose.
        for(String wing:List.of("wing_root_l","wing_root_r"))getBone(wing).ifPresent(b->{b.setHidden(true);b.setChildrenHidden(true);});
    }
    public static void normalizeMaster(GeoBone bone) {
        bone.setPosX(-bone.getPivotX());bone.setPosY(-bone.getPivotY());bone.setPosZ(-bone.getPivotZ());
    }
}
