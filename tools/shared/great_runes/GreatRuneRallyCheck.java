import com.tonywww.elder_bosses.combat.GreatRuneRally;
import com.tonywww.elder_bosses.item.EquipmentSettings;
import com.tonywww.elder_bosses.item.GreatRuneSettings;

/** Focused checks for latest-hit replacement, expiry, consumption of actual healing and conversion throttling. */
public final class GreatRuneRallyCheck {
    private static void equal(double actual,double expected) {
        if(!Double.isFinite(actual) || Math.abs(actual-expected)>1e-8) throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args) {
        var rally=new GreatRuneRally();
        rally.record(0,80,8);equal(rally.available(0),8);
        rally.consume(10,3,0);equal(rally.available(10),5);
        rally.record(40,80,6);equal(rally.available(79),6); // Replaces the partially recovered hit.
        equal(rally.available(80),6); // The replaced hit's expiry cannot clear the latest hit.
        rally.consume(80,2,0);equal(rally.available(119),4);
        rally.record(119,80,2);equal(rally.available(119),2); // A smaller hit also replaces the remainder.
        equal(rally.available(120),2);equal(rally.available(198),2);equal(rally.available(199),0);
        rally.record(200,80,4);rally.consume(201,20,0);equal(rally.available(201),0);
        rally.record(202,80,12);rally.record(202,80,3);equal(rally.available(202),3);
        rally.record(203,80,0);rally.record(203,80,-5);rally.record(203,80,Double.NaN);
        rally.record(203,80,Double.POSITIVE_INFINITY);equal(rally.available(203),3);
        rally.consume(203,-1,0);rally.consume(203,Double.NaN,0);equal(rally.available(203),3);
        equal(rally.available(282),0);
        rally.record(300,100,7);rally.consume(301,2,0);equal(rally.available(399),5);equal(rally.available(400),0);

        // A pause after each real conversion and a rolling 20-tick cap.
        var limited=new GreatRuneRally();
        limited.record(1000,80,100);
        equal(limited.convertible(1000,15),15);
        limited.consume(1000,6,5);
        equal(limited.convertible(1001,15),0);equal(limited.convertible(1004,15),0); // Still pausing.
        equal(limited.convertible(1005,15),9); // The second has 15-6 left.
        limited.consume(1005,9,5);
        equal(limited.convertible(1010,15),0);equal(limited.convertible(1019,15),0); // Cap reached in (999,1019].
        equal(limited.convertible(1020,15),6); // The tick-1000 conversion has left the window.
        equal(limited.convertible(1025,15),15);equal(limited.available(1025),85);
        limited.consume(1025,-1,5);limited.consume(1025,Double.NaN,5);
        equal(limited.convertible(1025,15),15); // Healing nothing starts no pause.
        equal(limited.convertible(1025,0),0); // Both cap parts at zero stop conversion.
        var unpaused=new GreatRuneRally();
        unpaused.record(0,80,20);unpaused.consume(0,4,0);equal(unpaused.convertible(0,10),6); // Interval 0: same tick.
        var small=new GreatRuneRally();small.record(0,80,4);equal(small.convertible(0,15),4); // Remaining rally caps it.
        small.record(0,80,9);equal(small.convertible(80,15),0); // Expired rally converts nothing.
        if(GreatRuneSettings.DEFAULT.rallyIntervalTicks()!=5) throw new AssertionError("Default rally interval must be 5 ticks");
        equal(GreatRuneSettings.DEFAULT.rallyPerSecondLimit(40),15); // 5 + 25% of 40.
        equal(GreatRuneSettings.DEFAULT.rallyPerSecondLimit(0),5);

        var equipment=com.tonywww.elder_bosses.item.EquipmentSettings.DEFAULT;
        var custom=new com.tonywww.elder_bosses.item.EquipmentSettings(equipment.blade(),equipment.greatsword(),
                new EquipmentSettings.Putrescence(.8,4.25,7,140,15,9.5,0,160),
                equipment.needleRotCapacity(),42.5,new com.tonywww.elder_bosses.item.AccessorySettings(.2,3,60,
                    java.util.List.of(.12,.18,.24,.32),65,.65,.25,.45,120,8,1.4,3,70,70,.09),
                new GreatRuneSettings(2,.3,.2,100,.75,7,3.5,.4,2,false));
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            new com.tonywww.elder_bosses.network.EquipmentSettingsPacket(custom).write(buffer);
            if(!com.tonywww.elder_bosses.network.EquipmentSettingsPacket.read(buffer).settings().equals(custom)
                    || buffer.isReadable()) throw new AssertionError("Equipment server settings packet did not round-trip");
        } finally { buffer.release(); }
        System.out.println("Great rune latest-hit replacement, expiry, healing consumption, conversion pause and per-second cap checks passed; no world launched.");
    }
}
