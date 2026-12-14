package dev.svcquickcall;

import dev.svcquickcall.network.QuickCallNetworking;
import dev.svcquickcall.server.CallManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class QuickCallMod implements ModInitializer {
    public static final String MOD_ID = "svc-quickcall";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        QuickCallNetworking.registerServerReceivers();
        ServerTickEvents.END_SERVER_TICK.register(CallManager::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(CallManager::setServer);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(CallManager::syncDirectory));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> CallManager.onDisconnect(handler.player.getUuid())));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> CallManager.shutdown());
        LOGGER.info("SVC QuickCall initialized");
    }
}
