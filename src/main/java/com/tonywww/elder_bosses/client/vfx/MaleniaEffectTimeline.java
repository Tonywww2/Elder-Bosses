package com.tonywww.elder_bosses.client.vfx;

/** Times are in the source animation clock shared with server contacts. */
public final class MaleniaEffectTimeline {
    private MaleniaEffectTimeline() {}

    public static int bladeWindow(String clip, double tick) {
        if (!Double.isFinite(tick)) return -1;
        if (clip.startsWith("source_")) return com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance()
                .bladeWindow(Integer.parseInt(clip.substring(7)),tick/20);
        return -1;
    }

    public static double trailLifetime(String clip) {
        if (!clip.startsWith("source_")) return 3;
        int id=Integer.parseInt(clip.substring(7))%1_000_000;
        return id==3010 || id==3038 || id==3030 || id==3033 || id==3034 ? 2 : 3;
    }

    public static double smooth(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    /** The presentation adapter settles into its native kneel at 24%.
     * Unfold while kneeling, before the return to standing at 70%. */
    public static float transitionWings(double sourceTick) {
        double duration=com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceBank.instance().clip(20001).duration()*20;
        return (float)smooth((sourceTick/duration-.26)/.34);
    }
}
