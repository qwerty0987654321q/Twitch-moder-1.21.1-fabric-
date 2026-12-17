package com.example.twitchmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class TwitchMod implements ModInitializer {
    public static final String ID = "twitchmod";

    public static final Item BAN_HAMMER = new BanHammerItem(
            new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof());

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, Identifier.of(ID, "ban_hammer"), BAN_HAMMER);
        Item tablet = Registry.register(Registries.ITEM, Identifier.of(ID, "mod_tablet"),
                new TabletItem(new Item.Settings().maxCount(1)));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(tablet));

        PayloadTypeRegistry.playC2S().register(Payloads.Action.ID, Payloads.Action.CODEC);
        PayloadTypeRegistry.playS2C().register(Payloads.State.ID, Payloads.State.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Action.ID, (payload, context) ->
                Game.handle(context.player(), payload.action(), payload.seq()));

        ServerTickEvents.END_SERVER_TICK.register(server ->
                server.getPlayerManager().getPlayerList().forEach(Game::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                Game.clear(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Game.clearAll());

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
                dispatcher.register(CommandManager.literal("twitchmod").executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                    Game.open(player);
                    return 1;
                })));
    }
}
