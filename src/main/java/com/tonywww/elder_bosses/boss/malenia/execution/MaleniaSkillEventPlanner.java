package com.tonywww.elder_bosses.boss.malenia.execution;

import com.tonywww.elder_bosses.boss.malenia.action.MaleniaActionCatalog;
import com.tonywww.elder_bosses.boss.malenia.config.MaleniaSkillConfigSnapshot;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaActionId;
import com.tonywww.elder_bosses.boss.malenia.domain.MaleniaPhase;
import com.tonywww.elder_bosses.boss.malenia.source.MaleniaSourceProgram;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Canonical plans for inspection; the controller selects a source variant per action. */
public final class MaleniaSkillEventPlanner {
    private MaleniaSkillEventPlanner() {}
    public static Map<MaleniaActionId,MaleniaActionPlan> createPlans(MaleniaSkillConfigSnapshot snapshot) {
        var catalog=new MaleniaActionCatalog(snapshot);
        var plans=new EnumMap<MaleniaActionId,MaleniaActionPlan>(MaleniaActionId.class);
        for(var id:MaleniaActionId.values()) plans.put(id,canonical(snapshot,catalog,id));
        return Collections.unmodifiableMap(plans);
    }
    public static MaleniaActionPlan createPlan(MaleniaSkillConfigSnapshot snapshot,MaleniaActionId id) {
        return canonical(snapshot,new MaleniaActionCatalog(snapshot),id);
    }
    private static MaleniaActionPlan canonical(MaleniaSkillConfigSnapshot snapshot,MaleniaActionCatalog catalog,MaleniaActionId id) {
        var phase=catalog.get(id).isAvailableIn(MaleniaPhase.PHASE_ONE)?MaleniaPhase.PHASE_ONE:MaleniaPhase.PHASE_TWO;
        return MaleniaSourceProgram.create(snapshot,id,phase,0,catalog.configuredTimeline(id)).plan();
    }
}
