package com.example.twitchmod;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Сохраняется вместе с миром. */
public class Progress extends PersistentState {
    public static class Entry {
        public int xp, coffee, best, automod, bonus, shields, claimed;
    }

    private final Map<UUID, Entry> players = new HashMap<>();
    private static final Type<Progress> TYPE = new Type<>(Progress::new, Progress::read, null);

    public static Progress of(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, TwitchMod.ID);
    }

    public Entry get(UUID id) {
        return players.computeIfAbsent(id, k -> new Entry());
    }

    private static Progress read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Progress p = new Progress();
        for (String key : nbt.getKeys()) {
            NbtCompound c = nbt.getCompound(key);
            Entry e = p.get(UUID.fromString(key));
            e.xp = c.getInt("xp");
            e.coffee = c.getInt("coffee");
            e.best = c.getInt("best");
            e.automod = c.getInt("automod");
            e.bonus = c.getInt("bonus");
            e.shields = c.getInt("shields");
            e.claimed = c.getInt("claimed");
        }
        return p;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        players.forEach((id, e) -> {
            NbtCompound c = new NbtCompound();
            c.putInt("xp", e.xp);
            c.putInt("coffee", e.coffee);
            c.putInt("best", e.best);
            c.putInt("automod", e.automod);
            c.putInt("bonus", e.bonus);
            c.putInt("shields", e.shields);
            c.putInt("claimed", e.claimed);
            nbt.put(id.toString(), c);
        });
        return nbt;
    }
}
