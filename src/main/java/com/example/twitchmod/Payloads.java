package com.example.twitchmod;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
    /** Клиент -> сервер. seq защищает от клика по уже сменившемуся сообщению. */
    public record Action(int action, int seq) implements CustomPayload {
        public static final Id<Action> ID = new Id<>(Identifier.of(TwitchMod.ID, "action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Action::action,
                PacketCodecs.VAR_INT, Action::seq,
                Action::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Сервер -> клиент: состояние экрана. */
    public record State(NbtCompound data) implements CustomPayload {
        public static final Id<State> ID = new Id<>(Identifier.of(TwitchMod.ID, "state"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.tuple(
                PacketCodecs.NBT_COMPOUND, State::data,
                State::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
}
