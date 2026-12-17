package com.example.twitchmod.client;

import com.example.twitchmod.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;

public class TwitchModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Payloads.State.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            if (client.currentScreen instanceof ModScreen screen) {
                screen.accept(payload.data());
            } else if (payload.data().getBoolean("open")) {
                client.setScreen(new ModScreen(payload.data()));
            }
        });
    }
}
