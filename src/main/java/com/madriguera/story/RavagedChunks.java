package com.madriguera.story;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Chunks del Overworld que la Marea ya ha arrasado (se guarda aparte para no inflar BurrowData). */
public final class RavagedChunks extends SavedData {
    final LongOpenHashSet done = new LongOpenHashSet();

    static RavagedChunks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(RavagedChunks::new, RavagedChunks::load, null), "madriguera_arrasado2"); // 2: repasa los chunks viejos para tirar los arboles que quedaron flotando
    }

    static RavagedChunks load(CompoundTag tag, HolderLookup.Provider reg) {
        RavagedChunks r = new RavagedChunks();
        for (long c : tag.getLongArray("Done")) {
            r.done.add(c);
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        tag.putLongArray("Done", done.toLongArray());
        return tag;
    }
}
