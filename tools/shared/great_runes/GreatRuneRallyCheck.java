import com.tonywww.elder_bosses.combat.GreatRuneRally;

/** Focused checks for latest-hit replacement, expiry and consumption of actual healing. */
public final class GreatRuneRallyCheck {
    private static void equal(double actual,double expected) {
        if(!Double.isFinite(actual) || Math.abs(actual-expected)>1e-8) throw new AssertionError(actual+" != "+expected);
    }
    public static void main(String[] args) {
        var rally=new GreatRuneRally();
        rally.record(0,80,8);equal(rally.available(0),8);
        rally.consume(10,3);equal(rally.available(10),5);
        rally.record(40,80,6);equal(rally.available(79),6); // Replaces the partially recovered hit.
        equal(rally.available(80),6); // The replaced hit's expiry cannot clear the latest hit.
        rally.consume(80,2);equal(rally.available(119),4);
        rally.record(119,80,2);equal(rally.available(119),2); // A smaller hit also replaces the remainder.
        equal(rally.available(120),2);equal(rally.available(198),2);equal(rally.available(199),0);
        rally.record(200,80,4);rally.consume(201,20);equal(rally.available(201),0);
        rally.record(202,80,12);rally.record(202,80,3);equal(rally.available(202),3);
        rally.record(203,80,0);rally.record(203,80,-5);rally.record(203,80,Double.NaN);
        rally.record(203,80,Double.POSITIVE_INFINITY);equal(rally.available(203),3);
        rally.consume(203,-1);rally.consume(203,Double.NaN);equal(rally.available(203),3);
        equal(rally.available(282),0);
        rally.record(300,100,7);rally.consume(301,2);equal(rally.available(399),5);equal(rally.available(400),0);
        var equipment=com.tonywww.elder_bosses.item.EquipmentSettings.DEFAULT;
        var custom=new com.tonywww.elder_bosses.item.EquipmentSettings(equipment.blade(),equipment.greatsword(),
                equipment.needleRotCapacity(),new com.tonywww.elder_bosses.item.AccessorySettings(.2,3,60,
                    java.util.List.of(.12,.18,.24,.32),65,.65,.25,.45,120,8,1.4,3,70,.7,.09),
                new com.tonywww.elder_bosses.item.GreatRuneSettings(2,.3,.2,100,.75,2,false));
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            new com.tonywww.elder_bosses.network.EquipmentSettingsPacket(custom).write(buffer);
            if(!com.tonywww.elder_bosses.network.EquipmentSettingsPacket.read(buffer).settings().equals(custom)
                    || buffer.isReadable()) throw new AssertionError("Accessory and great rune server settings packet did not round-trip");
        } finally { buffer.release(); }
        System.out.println("Great rune latest-hit replacement, configurable expiry and healing-consumption checks passed; no world launched.");
    }
}
