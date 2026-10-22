package com.tonywww.elder_bosses.checks;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.*;
import java.nio.file.*;
import java.util.*;

/** Opt-in asynchronous GPU timestamps and CPU timers; never included in default builds. */
public final class ShaderPerformanceClient {
    private record Sample(String name,int start,int end,long cpu) {}
    public record Token(String name,int start,long cpu) {}
    private static final Map<String,List<double[]>> DATA=new LinkedHashMap<>();
    private static final ArrayDeque<Sample> PENDING=new ArrayDeque<>();
    private static Boolean enabled;
    private static boolean sampling;
    private static boolean geometryChecked;
    private static long firstTick=Long.MIN_VALUE;
    private static int frames;
    private static Token whole;
    private ShaderPerformanceClient() {}
    public static boolean enabled() {
        if(enabled==null) enabled=Files.isRegularFile(Minecraft.getInstance().gameDirectory.toPath().resolve("shader-perf-label.txt"));
        return enabled;
    }
    public static void beginFrame() {
        if(!enabled()) return;
        if(!geometryChecked) {verifyGeometry();geometryChecked=true;}
        drain(false);long tick=Minecraft.getInstance().level.getGameTime();if(firstTick==Long.MIN_VALUE) firstTick=tick;
        sampling=tick-firstTick>=60 && (++frames%2==0);whole=begin("world_effects");
    }
    private static void verifyGeometry() {
        try {
            var renderer=com.tonywww.elder_bosses.client.indicator.ClientIndicatorRenderer.class;
            var method=renderer.getDeclaredMethod("geometry",com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.class,int.class,boolean.class);method.setAccessible(true);
            int checks=0;
            for(var shape:com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.values()) for(boolean flat:new boolean[]{false,true}) {
                Object reused=null;
                for(int change=0;change<6;change++) {
                    var point=new com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.Point(change<2?0:change,100+change,2);
                    var ranges=shape==com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.SECTOR?List.of(6f+change,90f):
                            shape.rangeCount()==2?List.of(2f+change,10f+change):List.of(6f+change);
                    var path=shape==com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.ShapeType.PATH?List.of(point,new com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.Point(8,107,10+change)):List.<com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.Point>of();
                    var snapshot=new com.tonywww.elder_bosses.network.IndicatorSnapshotPacket(0,change==5?"check:scarlet_phantoms:path":"check:geometry",
                            com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.SegmentSlot.CURRENT,
                            com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.StyleRole.HOLY_IVORY,
                            com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.Semantic.PHYSICAL,
                            com.tonywww.elder_bosses.network.IndicatorSnapshotPacket.IndicatorState.LOCKED,
                            shape,point,change*17,ranges,path,change,change,100,200,false);
                    int segments=change==4?16:32;
                    var expected=com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.create(snapshot,segments);
                    if(flat) expected=com.tonywww.elder_bosses.client.indicator.ClientIndicatorGeometry.flat(expected,point.y());
                    var actual=method.invoke(null,snapshot,segments,flat);
                    if(!expected.equals(actual)) throw new AssertionError("Cached geometry did not update: "+shape+" change="+change+" flat="+flat);
                    if(method.invoke(null,snapshot,segments,flat)!=actual) throw new AssertionError("Geometry not reused across passes");
                    reused=actual;checks+=2;
                }
                if(reused==null) throw new AssertionError("No geometry tested");
            }
            for(String name:List.of("GEOMETRY","FRAME_GEOMETRY","USED_GEOMETRY")) {
                var field=renderer.getDeclaredField(name);field.setAccessible(true);var value=field.get(null);
                if(value instanceof Map<?,?> map) map.clear();else ((Set<?>)value).clear();
            }
            System.out.println("SHADER_PERF geometry cache checks PASS: "+checks);
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(e);}
    }
    public static void endFrame() {end(whole);sampling=false;}
    public static Token begin(String name) {
        if(!sampling) return null;
        int q=GL15.glGenQueries();GL33.glQueryCounter(q,GL33.GL_TIMESTAMP);return new Token(name,q,System.nanoTime());
    }
    public static void end(Token token) {
        if(token==null) return;
        long cpu=System.nanoTime()-token.cpu();int q=GL15.glGenQueries();GL33.glQueryCounter(q,GL33.GL_TIMESTAMP);
        PENDING.addLast(new Sample(token.name(),token.start(),q,cpu));
    }
    private static void drain(boolean force) {
        while(!PENDING.isEmpty()) {
            var p=PENDING.peekFirst();if(!force && GL15.glGetQueryObjecti(p.end(),GL15.GL_QUERY_RESULT_AVAILABLE)==0) break;
            PENDING.removeFirst();long gpu=GL33.glGetQueryObjectui64(p.end(),GL15.GL_QUERY_RESULT)-GL33.glGetQueryObjectui64(p.start(),GL15.GL_QUERY_RESULT);
            GL15.glDeleteQueries(p.start());GL15.glDeleteQueries(p.end());
            DATA.computeIfAbsent(p.name(),n->new ArrayList<>()).add(new double[]{p.cpu()/1_000_000.0,gpu/1_000_000.0});
        }
    }
    public static void finish() {
        if(!enabled()) return;
        drain(true);var root=new JsonObject();var mc=Minecraft.getInstance();
        root.addProperty("gpu",GL11.glGetString(GL11.GL_RENDERER));root.addProperty("driver",GL11.glGetString(GL11.GL_VERSION));
        root.addProperty("width",mc.getMainRenderTarget().width);root.addProperty("height",mc.getMainRenderTarget().height);
        if(mc.getMainRenderTarget().width!=1920 || mc.getMainRenderTarget().height!=1080) throw new AssertionError("Performance target must be 1920x1080");
        root.addProperty("scene","32 holy columns, 12 gravity sources, 16 through-wall indicators; sampled every second frame after 60 ticks");
        var rows=new JsonArray();
        for(var entry:DATA.entrySet()) {
            var list=entry.getValue();var row=new JsonObject();row.addProperty("section",entry.getKey());row.addProperty("samples",list.size());
            for(int axis=0;axis<2;axis++) {
                final int coordinate=axis;double[] values=list.stream().mapToDouble(v->v[coordinate]).sorted().toArray();
                String prefix=axis==0?"cpu":"gpu";row.addProperty(prefix+"_median_ms",values[values.length/2]);row.addProperty(prefix+"_p95_ms",values[Math.min(values.length-1,(int)(values.length*.95))]);
            }
            rows.add(row);System.out.println("SHADER_PERF "+row);
        }
        root.add("results",rows);
        try {Files.writeString(mc.gameDirectory.toPath().resolve("shader-performance.json"),new GsonBuilder().setPrettyPrinting().create().toJson(root));}
        catch(Exception e) {throw new IllegalStateException("Cannot save GPU performance results",e);}
        if(DATA.getOrDefault("world_effects",List.of()).size()<100) throw new AssertionError("Insufficient steady performance samples");
    }
}
