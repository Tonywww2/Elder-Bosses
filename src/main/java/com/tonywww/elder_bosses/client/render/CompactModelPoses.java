package com.tonywww.elder_bosses.client.render;

import com.tonywww.elder_bosses.animation.CompactAnimation;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import net.minecraft.client.Minecraft;
import software.bernie.geckolib.cache.object.GeoBone;
import java.io.IOException;
import java.util.*;

/** One bounded immutable curve cache for bosses, cinematic actors and phantoms. */
public final class CompactModelPoses {
    private static final long BUDGET=64L*1024*1024;
    private static final Map<String,CompactAnimation.Bank> CACHE=new LinkedHashMap<>(16,.75f,true);
    private static long bytes;
    private CompactModelPoses(){}
    public static synchronized void clear(){CACHE.clear();bytes=0;}
    public static synchronized CompactAnimation.Clip clip(String json,String name){
        var bank=CACHE.get(json);
        if(bank==null){
            var resource=PlatformResourceLocation.id(CompactAnimation.resource(json));
            try(var input=Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).open()){bank=CompactAnimation.read(input,b->true);}
            catch(IOException e){throw new IllegalStateException("Cannot read animation "+resource,e);}
            // A bank larger than the budget is usable for this draw but never retained.
            if(bank.estimatedBytes()<=BUDGET){
                var iterator=CACHE.entrySet().iterator();
                while(bytes+bank.estimatedBytes()>BUDGET&&iterator.hasNext()){var old=iterator.next();bytes-=old.getValue().estimatedBytes();iterator.remove();}
                CACHE.put(json,bank);bytes+=bank.estimatedBytes();
            }
        }
        return bank.clip(name);
    }
    public static void apply(Iterable<?> bones,CompactAnimation.Clip clip,double ticks,boolean loop){
        double seconds=Math.max(0,ticks)/20;
        if(loop&&clip.duration()>0)seconds%=clip.duration();else seconds=Math.min(seconds,clip.duration());
        for(var registered:bones){
            var bone=(GeoBone)registered;
            var rest=bone.getInitialSnapshot();var local=clip.bones().get(bone.getName());
            bone.setHidden(false);bone.setChildrenHidden(false);
            for(int channel=0;channel<3;channel++){
                var track=local==null?null:local.channel(channel);
                float x,y,z;
                if(channel==0){x=rest.getRotX()+(track==null?0:(float)Math.toRadians(-track.at(seconds,0)));y=rest.getRotY()+(track==null?0:(float)Math.toRadians(-track.at(seconds,1)));z=rest.getRotZ()+(track==null?0:(float)Math.toRadians(track.at(seconds,2)));bone.setRotX(x);bone.setRotY(y);bone.setRotZ(z);}
                else if(channel==1){x=track==null?rest.getOffsetX():(float)track.at(seconds,0);y=track==null?rest.getOffsetY():(float)track.at(seconds,1);z=track==null?rest.getOffsetZ():(float)track.at(seconds,2);bone.setPosX(x);bone.setPosY(y);bone.setPosZ(z);}
                else{x=track==null?rest.getScaleX():(float)track.at(seconds,0);y=track==null?rest.getScaleY():(float)track.at(seconds,1);z=track==null?rest.getScaleZ():(float)track.at(seconds,2);bone.setScaleX(x);bone.setScaleY(y);bone.setScaleZ(z);}
            }
        }
    }
}
