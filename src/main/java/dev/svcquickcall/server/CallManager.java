package dev.svcquickcall.server;

import dev.svcquickcall.QuickCallMod;
import dev.svcquickcall.network.QuickCallPayloads;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;

public final class CallManager {
    private static final long REQUEST_TIMEOUT_TICKS = 20L * 20L;
    private static final Map<UUID, PendingCall> PENDING_BY_TARGET = new HashMap<>();
    private static final Map<UUID, ActiveCall> ACTIVE_BY_PLAYER = new HashMap<>();
    private static final Map<UUID, Boolean> DND = new HashMap<>();
    private static VoicechatServerApi voicechat;
    private static MinecraftServer server;

    private CallManager() {}

    public static void setVoicechat(VoicechatServerApi api) {
        voicechat = api;
    }

    public static void setServer(MinecraftServer minecraftServer) {
        server = minecraftServer;
    }

    public static void requestDirectorySync() {
        MinecraftServer current = server;
        if (current != null) current.execute(CallManager::syncDirectory);
    }

    public static void setDnd(UUID player, boolean enabled) {
        DND.put(player, enabled);
        syncDirectory();
    }

    public static void request(ServerPlayerEntity caller, UUID targetId) {
        UUID callerId = caller.getUuid();
        // Already busy: whatever the client shows about that call must stay as it is.
        if (ACTIVE_BY_PLAYER.containsKey(callerId) || PENDING_BY_TARGET.containsKey(callerId)
                || PENDING_BY_TARGET.values().stream().anyMatch(p -> p.caller.equals(callerId))) return;
        if (!ring(caller, targetId)) notifyState(caller, false, ""); // tell the caller instead of leaving them waiting
    }

    private static boolean ring(ServerPlayerEntity caller, UUID targetId) {
        ServerPlayerEntity target = server().getPlayerManager().getPlayer(targetId);
        if (target == null || caller.getUuid().equals(targetId) || voicechat == null) return false;
        if (DND.getOrDefault(targetId, false) || ACTIVE_BY_PLAYER.containsKey(targetId)
                || PENDING_BY_TARGET.containsKey(targetId)
                || PENDING_BY_TARGET.values().stream().anyMatch(p -> p.caller.equals(targetId))) return false;
        VoicechatConnection targetConnection = voicechat.getConnectionOf(targetId);
        VoicechatConnection callerConnection = voicechat.getConnectionOf(caller.getUuid());
        if (targetConnection == null || callerConnection == null || !targetConnection.isInstalled() || !callerConnection.isInstalled()) return false;

        if (!ServerPlayNetworking.canSend(target, QuickCallPayloads.Incoming.ID)) return false;
        PENDING_BY_TARGET.put(targetId, new PendingCall(caller.getUuid(), server().getTicks()));
        ServerPlayNetworking.send(target, new QuickCallPayloads.Incoming(caller.getUuid(), caller.getName().getString()));
        syncDirectory();
        return true;
    }

    public static void respond(ServerPlayerEntity target, UUID callerId, boolean accepted) {
        PendingCall pending = PENDING_BY_TARGET.get(target.getUuid());
        if (pending == null || !pending.caller.equals(callerId)) return;
        PENDING_BY_TARGET.remove(target.getUuid());
        ServerPlayerEntity caller = server().getPlayerManager().getPlayer(callerId);
        if (caller == null || !accepted) {
            if (caller != null) notifyState(caller, false, "");
            notifyState(target, false, "");
            syncDirectory();
            return;
        }
        if (ACTIVE_BY_PLAYER.containsKey(callerId) || ACTIVE_BY_PLAYER.containsKey(target.getUuid())) return;
        VoicechatConnection a = voicechat == null ? null : voicechat.getConnectionOf(callerId);
        VoicechatConnection b = voicechat == null ? null : voicechat.getConnectionOf(target.getUuid());
        if (a == null || b == null || !a.isInstalled() || !b.isInstalled()) {
            notifyState(caller, false, "");
            notifyState(target, false, "");
            syncDirectory();
            return;
        }
        cancelPendingFor(callerId);

        UUID oldA = a.getGroup() == null ? null : a.getGroup().getId();
        UUID oldB = b.getGroup() == null ? null : b.getGroup().getId();
        UUID callId = UUID.randomUUID();
        Group group = voicechat.groupBuilder()
                .setId(callId)
                .setName("QuickCall")
                .setPassword(null)
                .setPersistent(false)
                .setHidden(true)
                .setType(Group.Type.ISOLATED)
                .build();
        a.setGroup(group);
        b.setGroup(group);

        ActiveCall call = new ActiveCall(callerId, target.getUuid(), callId, oldA, oldB);
        ACTIVE_BY_PLAYER.put(callerId, call);
        ACTIVE_BY_PLAYER.put(target.getUuid(), call);
        notifyState(caller, true, target.getName().getString());
        notifyState(target, true, caller.getName().getString());
        syncDirectory();
    }

    /** Drops any request that is still ringing for this player. */
    private static void cancelPendingFor(UUID targetId) {
        PendingCall pending = PENDING_BY_TARGET.remove(targetId);
        if (pending == null) return;
        ServerPlayerEntity caller = server().getPlayerManager().getPlayer(pending.caller);
        ServerPlayerEntity target = server().getPlayerManager().getPlayer(targetId);
        if (caller != null) notifyState(caller, false, "");
        if (target != null) notifyState(target, false, "");
    }

    public static void endCall(UUID playerId) {
        ActiveCall call = ACTIVE_BY_PLAYER.get(playerId);
        if (call == null) {
            cancelOutgoing(playerId);
            return;
        }
        ACTIVE_BY_PLAYER.remove(call.first);
        ACTIVE_BY_PLAYER.remove(call.second);
        restore(call.first, call.groupId, call.oldFirstGroup);
        restore(call.second, call.groupId, call.oldSecondGroup);
        ServerPlayerEntity first = server().getPlayerManager().getPlayer(call.first);
        ServerPlayerEntity second = server().getPlayerManager().getPlayer(call.second);
        if (first != null) notifyState(first, false, "");
        if (second != null) notifyState(second, false, "");
        syncDirectory();
    }

    /** The caller hung up before anybody answered. */
    private static void cancelOutgoing(UUID callerId) {
        for (Map.Entry<UUID, PendingCall> entry : PENDING_BY_TARGET.entrySet()) {
            if (!entry.getValue().caller.equals(callerId)) continue;
            cancelPendingFor(entry.getKey());
            syncDirectory();
            return; // a player only ever has one request ringing
        }
    }

    private static void restore(UUID playerId, UUID callGroupId, UUID oldGroupId) {
        if (voicechat == null) return;
        VoicechatConnection connection = voicechat.getConnectionOf(playerId);
        if (connection == null) return;
        // Somebody who joined another group during the call chose that group: leave them in it.
        Group current = connection.getGroup();
        if (current != null && !current.getId().equals(callGroupId)) return;
        Group oldGroup = oldGroupId == null ? null : voicechat.getGroup(oldGroupId);
        connection.setGroup(oldGroup);
    }

    public static void onDisconnect(UUID playerId) {
        PENDING_BY_TARGET.remove(playerId);
        PENDING_BY_TARGET.entrySet().removeIf(entry -> {
            if (!entry.getValue().caller.equals(playerId)) return false;
            ServerPlayerEntity target = server().getPlayerManager().getPlayer(entry.getKey());
            if (target != null) notifyState(target, false, "");
            return true;
        });
        endCall(playerId);
        DND.remove(playerId);
        syncDirectory();
    }

    public static void tick(MinecraftServer minecraftServer) {
        server = minecraftServer;
        long now = minecraftServer.getTicks();
        boolean expired = false;
        Iterator<Map.Entry<UUID, PendingCall>> it = PENDING_BY_TARGET.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingCall> entry = it.next();
            if (now - entry.getValue().createdTick >= REQUEST_TIMEOUT_TICKS) {
                UUID callerId = entry.getValue().caller;
                ServerPlayerEntity caller = minecraftServer.getPlayerManager().getPlayer(callerId);
                if (caller != null) notifyState(caller, false, "");
                ServerPlayerEntity target = minecraftServer.getPlayerManager().getPlayer(entry.getKey());
                if (target != null) notifyState(target, false, "");
                it.remove();
                expired = true;
            }
        }
        if (expired) syncDirectory();
    }

    public static void syncDirectory() {
        if (server == null || voicechat == null) return;
        QuickCallPayloads.Directory payload = buildDirectory();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) sendDirectory(player, payload);
    }

    /** Sends the current directory to one player (used when their picker screen opens). */
    public static void sendDirectoryTo(ServerPlayerEntity player) {
        if (server == null || voicechat == null) return;
        sendDirectory(player, buildDirectory());
    }

    private static QuickCallPayloads.Directory buildDirectory() {
        List<QuickCallPayloads.DirectoryEntry> entries = new ArrayList<>();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            // The client must have QuickCall itself, otherwise it could never receive the ring signal.
            if (!ServerPlayNetworking.canSend(player, QuickCallPayloads.Incoming.ID)) continue;
            VoicechatConnection connection = voicechat.getConnectionOf(id);
            if (connection == null || !connection.isInstalled()) continue;
            if (DND.getOrDefault(id, false)) continue;
            if (ACTIVE_BY_PLAYER.containsKey(id) || PENDING_BY_TARGET.containsKey(id)) continue;
            entries.add(new QuickCallPayloads.DirectoryEntry(id, player.getName().getString()));
        }
        QuickCallMod.LOGGER.debug("QuickCall directory: {} callable player(s)", entries.size());
        return new QuickCallPayloads.Directory(entries);
    }

    private static void sendDirectory(ServerPlayerEntity player, QuickCallPayloads.Directory payload) {
        if (ServerPlayNetworking.canSend(player, QuickCallPayloads.Directory.ID)) ServerPlayNetworking.send(player, payload);
    }

    private static void notifyState(ServerPlayerEntity player, boolean active, String otherName) {
        if (!ServerPlayNetworking.canSend(player, QuickCallPayloads.CallState.ID)) return;
        ServerPlayNetworking.send(player, new QuickCallPayloads.CallState(active, otherName));
    }

    private static MinecraftServer server() {
        if (server == null) throw new IllegalStateException("Server not initialized");
        return server;
    }

    public static void shutdown() {
        for (UUID id : new HashSet<>(ACTIVE_BY_PLAYER.keySet())) endCall(id);
        PENDING_BY_TARGET.clear();
        DND.clear();
        voicechat = null;
        server = null;
    }

    private record PendingCall(UUID caller, long createdTick) {}
    private record ActiveCall(UUID first, UUID second, UUID groupId, UUID oldFirstGroup, UUID oldSecondGroup) {}
}
