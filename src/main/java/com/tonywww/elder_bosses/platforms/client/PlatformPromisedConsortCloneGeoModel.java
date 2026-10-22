package com.tonywww.elder_bosses.platforms.client;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortCloneEntity;
import software.bernie.geckolib.model.GeoModel;
//? if forge {
import software.bernie.geckolib.core.animation.AnimationState;
//?} else {
/*import software.bernie.geckolib.animation.AnimationState;
*///?}

/** Sample the clone's independent source clock without expanding the Gecko animation bank. */
public abstract class PlatformPromisedConsortCloneGeoModel extends GeoModel<PromisedConsortCloneEntity> {
    //? if forge {
    @Override
    public void handleAnimations(PromisedConsortCloneEntity entity,long instanceId,AnimationState<PromisedConsortCloneEntity> state) {
        entity.prepareSourceFrame(state.getPartialTick());
        afterAnimations(entity);
    }
    //?} else {
    /*@Override
    public void handleAnimations(PromisedConsortCloneEntity entity,long instanceId,AnimationState<PromisedConsortCloneEntity> state,float partialTick) {
        entity.prepareSourceFrame(partialTick);
        afterAnimations(entity);
    }
    *///?}
    protected abstract void afterAnimations(PromisedConsortCloneEntity entity);
}
