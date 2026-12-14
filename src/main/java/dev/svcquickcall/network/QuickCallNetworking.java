package dev.svcquickcall.network;

import dev.svcquickcall.server.CallManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class QuickCallNetworking {
    private QuickCallNetworking() {}

    public static void registerPayloadTypes() {
        PayloadTypeRegistry.playC2S().register(QuickCallPayloads.CallRequest.ID, QuickCallPayloads.CallRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(QuickCallPayloads.CallResponse.ID, QuickCallPayloads.CallResponse.CODEC);
        PayloadTypeRegistry.playC2S().register(QuickCallPayloads.CallEnd.ID, QuickCallPayloads.CallEnd.CODEC);
        PayloadTypeRegistry.playC2S().register(QuickCallPayloads.ToggleDnd.ID, QuickCallPayloads.ToggleDnd.CODEC);
        PayloadTypeRegistry.playC2S().register(QuickCallPayloads.DirectoryRequest.ID, QuickCallPayloads.DirectoryRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(QuickCallPayloads.Directory.ID, QuickCallPayloads.Directory.CODEC);
        PayloadTypeRegistry.playS2C().register(QuickCallPayloads.Incoming.ID, QuickCallPayloads.Incoming.CODEC);
        PayloadTypeRegistry.playS2C().register(QuickCallPayloads.CallState.ID, QuickCallPayloads.CallState.CODEC);
    }

    public static void registerServerReceivers() {
        registerPayloadTypes();
        ServerPlayNetworking.registerGlobalReceiver(QuickCallPayloads.CallRequest.ID,
                (payload, context) -> context.server().execute(() -> CallManager.request(context.player(), payload.target())));
        ServerPlayNetworking.registerGlobalReceiver(QuickCallPayloads.CallResponse.ID,
                (payload, context) -> context.server().execute(() -> CallManager.respond(context.player(), payload.caller(), payload.accepted())));
        ServerPlayNetworking.registerGlobalReceiver(QuickCallPayloads.CallEnd.ID,
                (payload, context) -> context.server().execute(() -> CallManager.endCall(context.player().getUuid())));
        ServerPlayNetworking.registerGlobalReceiver(QuickCallPayloads.DirectoryRequest.ID,
                (payload, context) -> context.server().execute(() -> CallManager.sendDirectoryTo(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(QuickCallPayloads.ToggleDnd.ID,
                (payload, context) -> context.server().execute(() -> CallManager.setDnd(context.player().getUuid(), payload.enabled())));
    }
}
