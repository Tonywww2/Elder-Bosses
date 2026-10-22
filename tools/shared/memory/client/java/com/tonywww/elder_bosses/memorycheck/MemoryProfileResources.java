package com.tonywww.elder_bosses.memorycheck;

import com.google.gson.*;
import com.mojang.blaze3d.platform.GlStateManager;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

/** Read-only resource inventory alongside HPROF; GL sizes are storage budgets, not measured VRAM residency. */
final class MemoryProfileResources {
    static void capture(String label)throws Exception{
        var mc=Minecraft.getInstance();var out=new JsonObject();out.addProperty("label",label);
        out.addProperty("gl_vendor",GL11.glGetString(GL11.GL_VENDOR));out.addProperty("gl_renderer",GL11.glGetString(GL11.GL_RENDERER));
        var textures=new JsonArray();var seen=new HashSet<Integer>();long storage=0;
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try{
            for(var field:mc.getTextureManager().getClass().getDeclaredFields()){
                if(!Map.class.isAssignableFrom(field.getType())||!field.trySetAccessible())continue;
                for(var entry:((Map<?,?>)field.get(mc.getTextureManager())).entrySet()){
                    if(!(entry.getValue() instanceof AbstractTexture texture))continue;
                    int id=texture.getId();if(!seen.add(id))continue;GlStateManager._bindTexture(id);
                    var row=new JsonObject();row.addProperty("resource",entry.getKey().toString());row.addProperty("class",texture.getClass().getName());
                    row.addProperty("id",id);var levels=new JsonArray();long bytes=0;
                    for(int level=0;level<15;level++){
                        int width=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,level,GL11.GL_TEXTURE_WIDTH);
                        int height=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,level,GL11.GL_TEXTURE_HEIGHT);if(width==0||height==0)break;
                        int bits=0;for(int channel:new int[]{GL11.GL_TEXTURE_RED_SIZE,GL11.GL_TEXTURE_GREEN_SIZE,GL11.GL_TEXTURE_BLUE_SIZE,GL11.GL_TEXTURE_ALPHA_SIZE,GL14.GL_TEXTURE_DEPTH_SIZE})bits+=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,level,channel);
                        long size=(long)width*height*bits/8;
                        boolean compressed=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,level,GL13.GL_TEXTURE_COMPRESSED)!=0;
                        if(compressed)size=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,level,GL13.GL_TEXTURE_COMPRESSED_IMAGE_SIZE);
                        bytes+=size;var item=new JsonObject();item.addProperty("level",level);item.addProperty("width",width);item.addProperty("height",height);item.addProperty("bits_per_pixel",bits);item.addProperty("bytes",size);item.addProperty("compressed",compressed);levels.add(item);
                    }
                    row.add("levels",levels);row.addProperty("storage_bytes",bytes);storage+=bytes;textures.add(row);
                }
            }
        }finally{GlStateManager._bindTexture(previous);}
        out.add("textures",textures);out.addProperty("registered_texture_storage_bytes",storage);
        out.addProperty("texture_scope","Registered TextureManager 2D textures only; excludes render targets, driver overhead and actual residency. Not Java heap.");
        var entities=new JsonArray();if(mc.level!=null)for(var entity:mc.level.entitiesForRendering()){
            if(!entity.getType().toString().contains("elder_bosses"))continue;var row=new JsonObject();row.addProperty("type",entity.getType().toString());
            for(String method:List.of("animationClip","sourcePoseId","animationTime"))try{row.addProperty(method,String.valueOf(entity.getClass().getMethod(method).invoke(entity)));}catch(NoSuchMethodException ignored){}
            entities.add(row);
        }out.add("entities",entities);
        Files.writeString(Path.of(label+"-resources.json"),new GsonBuilder().setPrettyPrinting().create().toJson(out));
    }
}
