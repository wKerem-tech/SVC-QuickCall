package dev.svcquickcall.client;

import dev.svcquickcall.QuickCallMod;
import dev.svcquickcall.network.QuickCallPayloads;
import net.minecraft.network.packet.CustomPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

public final class ClientCallState {
    private static List<QuickCallPayloads.DirectoryEntry> directory = List.of();
    private static UUID incomingCaller;
    private static String incomingName;
    private static boolean inCall;
    private static String callName = "";
    private static final long RING_MILLIS = 21_000L; // the server gives up after 20 seconds
    private static String outgoingName;
    private static long outgoingUntil;

    private ClientCallState() {}

    /**
     * Sends a C2S payload. A Fabric server announces our channels, but a Paper server running the QuickCall plugin
     * does not (plugin channels), so ClientPlayNetworking.canSend() cannot be used as a gate here. If the server
     * has neither the mod nor the plugin the packet is simply ignored.
     */
    private static void send(CustomPayload payload) {
        if (MinecraftClient.getInstance().getNetworkHandler() == null) return;
        try {
            ClientPlayNetworking.send(payload);
        } catch (Throwable t) {
            QuickCallMod.LOGGER.debug("Could not send {}", payload.getId().id(), t);
        }
    }

    public static void loadConfig() {
        QuickCallSettings.load();
    }
    public static void setDndFromSettings(boolean enabled) {
        if (QuickCallSettings.dnd() != enabled) QuickCallSettings.setDnd(enabled);
        send(new QuickCallPayloads.ToggleDnd(enabled));
    }
    public static void setDirectory(List<QuickCallPayloads.DirectoryEntry> players) {
        directory = List.copyOf(players);
        // If the picker is already open, rebuild its buttons with the fresh list.
        if (MinecraftClient.getInstance().currentScreen instanceof PlayerPickerScreen picker) picker.refresh();
    }
    public static void requestDirectory() {
        send(new QuickCallPayloads.DirectoryRequest());
    }
    public static List<QuickCallPayloads.DirectoryEntry> directory() { return directory; }
    public static void incoming(UUID caller, String name) {
        incomingCaller = caller;
        incomingName = name;
        if (QuickCallSettings.ringtone() && !QuickCallSettings.dnd()) RingtonePlayer.start();
    }
    public static String incomingName() { return incomingName; }
    public static boolean inCall() { return inCall; }
    public static String callName() { return callName; }
    public static boolean dnd() { return QuickCallSettings.dnd(); }
    public static void toggleDnd() {
        setDndFromSettings(!QuickCallSettings.dnd());
    }
    public static void callState(boolean active, String otherName) {
        inCall = active;
        callName = otherName;
        outgoingName = null;
        RingtonePlayer.stop();
        if (!active) { incomingCaller = null; incomingName = null; }
    }
    public static void request(UUID target, String name) {
        outgoingName = name;
        outgoingUntil = System.currentTimeMillis() + RING_MILLIS;
        send(new QuickCallPayloads.CallRequest(target));
    }
    /** Who we are ringing right now, or null. */
    public static String outgoingName() {
        if (outgoingName != null && System.currentTimeMillis() > outgoingUntil) outgoingName = null;
        return outgoingName;
    }
    public static void answer(boolean accepted) {
        RingtonePlayer.stop();
        if (incomingCaller != null) send(new QuickCallPayloads.CallResponse(incomingCaller, accepted));
        incomingCaller = null;
        incomingName = null;
    }
    public static void hangUp() {
        send(new QuickCallPayloads.CallEnd());
        inCall = false;
        outgoingName = null;
    }
    public static void reset() {
        RingtonePlayer.stop();
        directory = List.of();
        incomingCaller = null;
        incomingName = null;
        inCall = false;
        outgoingName = null;
        callName = "";
    }
    public static void tick(MinecraftClient client) {
        if (incomingCaller == null || client.currentScreen != null) return;
        if (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_Y)) answer(true);
        else if (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_N)) answer(false);
    }
}
