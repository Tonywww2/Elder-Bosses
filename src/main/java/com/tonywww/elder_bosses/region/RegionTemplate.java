package com.tonywww.elder_bosses.region;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** A chunk directory plus independently compressed, little-endian 16³ block sections.
 * No city-sized decompression on travel, no mutable chunk arrays shared by worker threads. */
public final class RegionTemplate {
    private final Map<Long,byte[]> chunks;
    private final RegionPlan plan;

    public RegionTemplate(LegacyRegion region) {
        plan=RegionPlan.of(region);
        try(var in=new DataInputStream(RegionPlan.resource(region,"ebmap"))) {
            if(in.readInt()!=0x45424331)throw new IOException("Invalid EBC1 region header");
            int size=in.readInt();
            if(size<1 || size>8192) throw new IOException("Invalid region size");
            var entries=new HashMap<Long,byte[]>(size);
            for(int i=0;i<size;i++) {
                long key=ChunkPos.asLong(in.readShort(),in.readShort());
                int length=in.readInt();
                if(length<=0 || length>400000)throw new IOException("Invalid chunk length");
                byte[] bytes=new byte[length];
                in.readFully(bytes);
                if(entries.put(key,bytes)!=null)throw new IOException("Duplicate region chunk");
            }
            if(in.read()!=-1)throw new IOException("Extra region data");
            chunks=Map.copyOf(entries);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load region "+region,e);
        }
    }

    private interface Section { void read(int y, byte[] indices); }

    private void visit(int x, int z, Section sink) {
        var plot=RegionPlot.at(x,z);
        var data=chunks.get(ChunkPos.asLong((x-plot.x())>>4, (z-plot.z())>>4));
        if(data==null)return;
        try(var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)))) {
            int count=in.readUnsignedByte();
            byte[] indices=new byte[8192];
            int previous=-1;
            for(int i=0;i<count;i++){
                int section=in.readUnsignedByte();
                if(section<=previous || section>=LegacyRegion.HEIGHT/16)
                    throw new IOException("Invalid region section "+section);
                previous=section;
                in.readFully(indices);
                sink.read(LegacyRegion.MIN_Y+16*section,indices);
            }
            if(in.read()!=-1)throw new IOException("Extra section data");
        } catch(IOException ex) {
            throw new IllegalStateException("Corrupt region chunk at "+x+","+z,ex);
        }
    }

    public void place(ChunkAccess chunk) {
        int x=chunk.getPos().getMinBlockX(), z=chunk.getPos().getMinBlockZ();
        var p=new BlockPos.MutableBlockPos();
        visit(x,z,(y,data)->{
            for(int i=0;i<4096;i++){
                int id=index(data,i);
                if(id==0)continue;
                p.set(x+(i&15), y+(i>>8), z+((i>>4)&15));
                chunk.setBlockState(p,plan.palette.get(id),false);
            }
        });
    }

    private static int index(byte[] data,int i){
        return (data[i*2]&255) | (data[i*2+1]&255)<<8;
    }

    public BlockState[] column(int x, int z, LevelHeightAccessor level) {
        BlockState[] column=new BlockState[level.getHeight()];
        Arrays.fill(column,Blocks.AIR.defaultBlockState());
        int offset=(z&15)*16+(x&15);
        visit(x,z,(y,data)->{
            for(int dy=0;dy<16;dy++){
                int i=y+dy-level.getMinBuildHeight();
                if(i>=0 && i<column.length)column[i]=plan.palette.get(index(data,dy*256+offset));
            }
        });
        return column;
    }
}
