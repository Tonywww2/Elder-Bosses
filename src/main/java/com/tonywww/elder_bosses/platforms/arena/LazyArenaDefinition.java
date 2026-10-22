package com.tonywww.elder_bosses.platforms.arena;

import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.Registry;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;

/** Generation threads share one validated definition. Values never strongly capture their weak resource-map key. */
final class LazyArenaDefinition<T> {
    private final WeakReference<ResourceManager> resources;
    private final Registry<Block> blocks;
    private final BiFunction<ResourceManager,Registry<Block>,Optional<T>> loader;
    private final boolean present;
    private Optional<T> loaded;
    LazyArenaDefinition(ResourceManager resources,Registry<Block> blocks,boolean present,
                        BiFunction<ResourceManager,Registry<Block>,Optional<T>> loader){
        this.resources=new WeakReference<>(resources);this.blocks=blocks;this.present=present;this.loader=loader;
    }
    boolean present(){return present;}
    synchronized Optional<T> get(){
        if(!present)return Optional.empty();
        if(loaded==null){
            var source=resources.get();if(source==null)throw new IllegalStateException("Arena resources expired before generation");
            loaded=loader.apply(source,blocks);
        }
        return loaded;
    }
}
