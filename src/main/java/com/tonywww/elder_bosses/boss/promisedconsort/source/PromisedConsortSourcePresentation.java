package com.tonywww.elder_bosses.boss.promisedconsort.source;

/** Source visual windows, evaluated on the same actor clock as the pose. */
public final class PromisedConsortSourcePresentation {
    private PromisedConsortSourcePresentation() {}
    /** These paired/continuous clips cannot tolerate a controller transition
     * frame sampled at zero instead of the authoritative actor clock. */
    public static boolean explicitModelPose(PromisedConsortSourcePlayback playback) {
        if(playback==null || playback.actor().actionSequence()>=(1L<<60)) return false;
        return switch(playback.actor().taeId()) {case 4100,20012,3033,3034,3035,3036->true;default->false;};
    }
    public static boolean airborne(PromisedConsortSourcePlayback playback,long world) {
        var bank=PromisedConsortSourceAssets.bank();long at=playback.sourceMicros(world);
        for(var event:bank.requireClip(playback.actor().taeId()).events()) {
            if(event.type()!=0 || event.startMicros()>at || event.endMicros()>=0 && at>=event.endMicros()
                    || event.stateInfo()!=0 && event.stateInfo()!=playback.actor().stateInfo()) continue;
            var jump=bank.jumpTables().get(playback.actor().taeId()).get(event.index());
            if(jump!=null && (jump.id()==27 || jump.id()==129 || jump.id()==113)) return true;
        }
        return false;
    }
    public static float opacity(PromisedConsortSourcePlayback playback,long world) {
        if(playback==null) return 1;
        long at=playback.sourceMicros(world);float alpha=1;
        for(var e:PromisedConsortSourceAssets.bank().requireClip(playback.actor().taeId()).events()) {
            if(e.type()!=193 || e.startMicros()>at || e.endMicros()>=0 && at>=e.endMicros()) continue;
            var row=PromisedConsortSourceExecutionData.get().eventFields(playback.actor().taeId(),e.index());
            double start=PromisedConsortSourceExecutionData.number(row,"Opacity at Event Start"),end=PromisedConsortSourceExecutionData.number(row,"Opacity at Event End");
            double t=e.endMicros()>e.startMicros()?(at-e.startMicros())/(double)(e.endMicros()-e.startMicros()):0;
            alpha=(float)(start+(end-start)*t);
        }
        return Math.max(0,Math.min(1,alpha));
    }
}
