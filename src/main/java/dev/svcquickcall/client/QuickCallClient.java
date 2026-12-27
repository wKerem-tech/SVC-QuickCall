package dev.svcquickcall.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import dev.svcquickcall.network.QuickCallPayloads;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class QuickCallClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientCallState.loadConfig();
        registerReceivers();
        VoiceChatButtons.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientCallState.reset());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ClientCallState.setDndFromSettings(ClientCallState.dnd()));
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientCallState.tick(client));
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> renderIncoming(drawContext));
    }

    private static void registerReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(QuickCallPayloads.Directory.ID,
                (payload, context) -> context.client().execute(() -> ClientCallState.setDirectory(payload.players())));
        ClientPlayNetworking.registerGlobalReceiver(QuickCallPayloads.Incoming.ID,
                (payload, context) -> context.client().execute(() -> ClientCallState.incoming(payload.caller(), payload.callerName())));
        ClientPlayNetworking.registerGlobalReceiver(QuickCallPayloads.CallState.ID,
                (payload, context) -> context.client().execute(() -> ClientCallState.callState(payload.active(), payload.otherName())));
    }

    private static void renderIncoming(DrawContext context) {
        if (!QuickCallSettings.notifications()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int x = client.getWindow().getScaledWidth() / 2;
        if (ClientCallState.outgoingName() != null) {
            context.drawCenteredTextWithShadow(client.textRenderer,
                    Text.literal("Calling " + ClientCallState.outgoingName() + "..."), x, 12, 0xFFFFFFFF);
            return;
        }
        if (ClientCallState.incomingName() == null) return;
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(ClientCallState.incomingName() + " is calling...  [Y] Accept  [N] Decline"),
                x, 12, 0xFFFFFFFF);
    }
}
