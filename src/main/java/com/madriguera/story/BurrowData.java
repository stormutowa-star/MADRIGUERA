package com.madriguera.story;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Estado persistente de la historia (un unico registro por mundo, guardado en el Overworld). */
public final class BurrowData extends SavedData {
    public Burrow burrow;
    public int phase;
    public int t;
    public boolean guiding;
    public boolean kidHidden;
    public final UUID[] otters = new UUID[3];
    /** Decision con Nerea: Script.ANY (aun no), HELPED o REFUSED. */
    public int choice;
    /** Se ha preguntado al jugador y se espera su respuesta. */
    public boolean deciding;
    public UUID girl;
    /** Progreso del arrasado del mundo tras la Marea: -1 = no empezado; si no, columnas ya procesadas. */
    public int ravage = -1;
    // ---- capitulo 2
    public UUID iker;
    /** Nerea te sigue (FOLLOW) en vez de tener un sitio. */
    public boolean follow;
    /** Altura del suelo del campamento de Nerea y de la torre; MIN_VALUE = aun sin construir. */
    public int campY = Integer.MIN_VALUE, towerY = Integer.MIN_VALUE;
    /** Pistas del camino ya vistas (bits). */
    public int signs;
    /** Sitios de Nerea e Iker en el capitulo 2 (null = sin sitio). */
    public BlockPos girlHome, ikerHome;
    // ---- capitulo 3
    public UUID anselmo;
    public BlockPos anselmoHome;
    /** Lo que le dijiste a Nerea en el barco: 0 = aun nada, Script.LOVED (novios) o Script.FRIENDS. */
    public int love;
    /** La ventana de la confesion esta abierta: el guion espera la respuesta. */
    public boolean asking;
    /** Altura del suelo del barco varado y del faro; MIN_VALUE = aun sin construir. */
    public int restY = Integer.MIN_VALUE, faroY = Integer.MIN_VALUE;
    /** Capitulo 4: altura del borde de la sima del fondo al descubierto; MIN_VALUE = aun sin abrir. */
    public int simaY = Integer.MIN_VALUE;
    // ---- capitulo 5
    /** Lia Pardo, la nutria del valle que esta en la torre. */
    public UUID pardo;
    /** Altura del suelo donde quedo la capsula que escupio la sima; MIN_VALUE = aun no ha salido. */
    public int podY = Integer.MIN_VALUE;
    // ---- capitulo final
    /** El abuelo en su forma real (BigotesEntity). */
    public UUID boss;
    /** Los jugadores estan transformados (super saiyajin furia): efectos, vuelo y el ki en la mano. */
    public boolean rage;
    /** Donde cayeron Nerea, Anselmo, Iker y Lia (indices Finale.DEAD_*): sus esferas se quedan ahi y ahi vuelven a la vida. */
    public final BlockPos[] deadAt = new BlockPos[4];
    /** El deseo esta concedido: la Marea deja de arrasar y el mundo se restaura (story/Restore). */
    public boolean restored;

    public static BurrowData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(BurrowData::new, BurrowData::load, null), "madriguera");
    }

    public boolean built() {
        return burrow != null;
    }

    static BurrowData load(CompoundTag tag, HolderLookup.Provider reg) {
        BurrowData d = new BurrowData();
        if (tag.contains("Origin")) {
            d.burrow = new Burrow(BlockPos.of(tag.getLong("Origin")), Direction.from2DDataValue(tag.getInt("Dir")), tag.getInt("Steps"));
        }
        d.phase = tag.getInt("Phase");
        d.t = tag.getInt("T");
        d.guiding = tag.getBoolean("Guiding");
        d.kidHidden = tag.getBoolean("KidHidden");
        d.choice = tag.getInt("Choice");
        d.deciding = tag.getBoolean("Deciding");
        d.ravage = tag.contains("Ravage") ? tag.getInt("Ravage") : -1;
        if (tag.hasUUID("Girl")) {
            d.girl = tag.getUUID("Girl");
        }
        if (tag.hasUUID("Iker")) {
            d.iker = tag.getUUID("Iker");
        }
        d.follow = tag.getBoolean("Follow");
        d.campY = tag.contains("CampY") ? tag.getInt("CampY") : Integer.MIN_VALUE;
        d.towerY = tag.contains("TowerY") ? tag.getInt("TowerY") : Integer.MIN_VALUE;
        d.signs = tag.getInt("Signs");
        d.girlHome = tag.contains("GirlHome") ? BlockPos.of(tag.getLong("GirlHome")) : null;
        d.ikerHome = tag.contains("IkerHome") ? BlockPos.of(tag.getLong("IkerHome")) : null;
        if (tag.hasUUID("Anselmo")) {
            d.anselmo = tag.getUUID("Anselmo");
        }
        d.anselmoHome = tag.contains("AnselmoHome") ? BlockPos.of(tag.getLong("AnselmoHome")) : null;
        d.love = tag.getInt("Love");
        d.asking = tag.getBoolean("Asking");
        d.restY = tag.contains("RestY") ? tag.getInt("RestY") : Integer.MIN_VALUE;
        d.faroY = tag.contains("FaroY") ? tag.getInt("FaroY") : Integer.MIN_VALUE;
        d.simaY = tag.contains("SimaY") ? tag.getInt("SimaY") : Integer.MIN_VALUE;
        if (tag.hasUUID("Pardo")) {
            d.pardo = tag.getUUID("Pardo");
        }
        d.podY = tag.contains("PodY") ? tag.getInt("PodY") : Integer.MIN_VALUE;
        if (tag.hasUUID("Boss")) {
            d.boss = tag.getUUID("Boss");
        }
        d.rage = tag.getBoolean("Rage");
        d.restored = tag.getBoolean("Restored");
        for (int i = 0; i < d.deadAt.length; i++) {
            d.deadAt[i] = tag.contains("DeadAt" + i) ? BlockPos.of(tag.getLong("DeadAt" + i)) : null;
        }
        for (int i = 0; i < 3; i++) {
            if (tag.hasUUID("Otter" + i)) {
                d.otters[i] = tag.getUUID("Otter" + i);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        if (burrow != null) {
            tag.putLong("Origin", burrow.origin().asLong());
            tag.putInt("Dir", burrow.fwd().get2DDataValue());
            tag.putInt("Steps", burrow.steps());
        }
        tag.putInt("Phase", phase);
        tag.putInt("T", t);
        tag.putBoolean("Guiding", guiding);
        tag.putBoolean("KidHidden", kidHidden);
        tag.putInt("Choice", choice);
        tag.putBoolean("Deciding", deciding);
        tag.putInt("Ravage", ravage);
        if (girl != null) {
            tag.putUUID("Girl", girl);
        }
        if (iker != null) {
            tag.putUUID("Iker", iker);
        }
        tag.putBoolean("Follow", follow);
        if (campY != Integer.MIN_VALUE) {
            tag.putInt("CampY", campY);
        }
        if (towerY != Integer.MIN_VALUE) {
            tag.putInt("TowerY", towerY);
        }
        tag.putInt("Signs", signs);
        if (girlHome != null) {
            tag.putLong("GirlHome", girlHome.asLong());
        }
        if (ikerHome != null) {
            tag.putLong("IkerHome", ikerHome.asLong());
        }
        if (anselmo != null) {
            tag.putUUID("Anselmo", anselmo);
        }
        if (anselmoHome != null) {
            tag.putLong("AnselmoHome", anselmoHome.asLong());
        }
        tag.putInt("Love", love);
        tag.putBoolean("Asking", asking);
        if (restY != Integer.MIN_VALUE) {
            tag.putInt("RestY", restY);
        }
        if (faroY != Integer.MIN_VALUE) {
            tag.putInt("FaroY", faroY);
        }
        if (simaY != Integer.MIN_VALUE) {
            tag.putInt("SimaY", simaY);
        }
        if (pardo != null) {
            tag.putUUID("Pardo", pardo);
        }
        if (podY != Integer.MIN_VALUE) {
            tag.putInt("PodY", podY);
        }
        if (boss != null) {
            tag.putUUID("Boss", boss);
        }
        tag.putBoolean("Rage", rage);
        tag.putBoolean("Restored", restored);
        for (int i = 0; i < deadAt.length; i++) {
            if (deadAt[i] != null) {
                tag.putLong("DeadAt" + i, deadAt[i].asLong());
            }
        }
        for (int i = 0; i < 3; i++) {
            if (otters[i] != null) {
                tag.putUUID("Otter" + i, otters[i]);
            }
        }
        return tag;
    }
}
