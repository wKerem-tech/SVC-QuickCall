package dev.svcquickcall.paper;

import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Server-authoritative call state (Paper port of the Fabric CallManager).
 * Everything here runs on the main server thread. Only UUIDs are stored, never Player objects.
 */
final class CallManager {
    private static final long REQUEST_TIMEOUT_MILLIS = 20_000L;

    private final QuickCallPlugin plugin;
    private final Map<UUID, PendingCall> pendingByTarget = new HashMap<>();
    private final Map<UUID, ActiveCall> activeByPlayer = new HashMap<>();
    private final Set<UUID> dnd = new HashSet<>();
    /** Players whose client has told us it runs the QuickCall mod (it sends its DND state when joining). */
    private final Set<UUID> modded = new HashSet<>();
    private VoicechatServerApi voicechat;

    CallManager(QuickCallPlugin plugin) {
        this.plugin = plugin;
    }

    void setVoicechat(VoicechatServerApi api) {
        this.voicechat = api;
        if (api != null) syncDirectory();
    }

    // ---------------------------------------------------------------- client -> server

    /** Any QuickCall packet proves the client has the mod. */
    void markModded(Player player) {
        if (modded.add(player.getUniqueId())) syncDirectory();
    }

    void setDnd(Player player, boolean enabled) {
        markModded(player);
        if (enabled) dnd.add(player.getUniqueId()); else dnd.remove(player.getUniqueId());
        syncDirectory();
    }

    void request(Player caller, UUID targetId) {
        markModded(caller);
        UUID callerId = caller.getUniqueId();
        // Already busy: whatever the client shows about that call must stay as it is.
        if (activeByPlayer.containsKey(callerId) || pendingByTarget.containsKey(callerId)) return;
        for (PendingCall p : pendingByTarget.values()) if (p.caller.equals(callerId)) return;
        if (!ring(caller, targetId)) notifyState(caller, false, ""); // tell the caller instead of leaving them waiting
    }

    private boolean ring(Player caller, UUID targetId) {
        Player target = Bukkit.getPlayer(targetId);
        UUID callerId = caller.getUniqueId();
        if (target == null || callerId.equals(targetId) || voicechat == null) return false;
        if (!modded.contains(targetId) || dnd.contains(targetId)) return false;
        if (activeByPlayer.containsKey(targetId) || pendingByTarget.containsKey(targetId)) return false;
        for (PendingCall p : pendingByTarget.values()) if (p.caller.equals(targetId)) return false;
        VoicechatConnection targetConn = voicechat.getConnectionOf(targetId);
        VoicechatConnection callerConn = voicechat.getConnectionOf(callerId);
        if (targetConn == null || callerConn == null || !targetConn.isInstalled() || !callerConn.isInstalled()) return false;

        pendingByTarget.put(targetId, new PendingCall(callerId, System.currentTimeMillis()));
        send(target, Wire.INCOMING, Wire.incoming(callerId, caller.getName()));
        syncDirectory();
        return true;
    }

    void respond(Player target, UUID callerId, boolean accepted) {
        markModded(target);
        UUID targetId = target.getUniqueId();
        PendingCall pending = pendingByTarget.get(targetId);
        if (pending == null || !pending.caller.equals(callerId)) return;
        pendingByTarget.remove(targetId);

        Player caller = Bukkit.getPlayer(callerId);
        if (caller == null || !accepted) {
            if (caller != null) notifyState(caller, false, "");
            notifyState(target, false, "");
            syncDirectory();
            return;
        }
        if (activeByPlayer.containsKey(callerId) || activeByPlayer.containsKey(targetId)) return;
        VoicechatConnection a = voicechat == null ? null : voicechat.getConnectionOf(callerId);
        VoicechatConnection b = voicechat == null ? null : voicechat.getConnectionOf(targetId);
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

        ActiveCall call = new ActiveCall(callerId, targetId, callId, oldA, oldB);
        activeByPlayer.put(callerId, call);
        activeByPlayer.put(targetId, call);
        notifyState(caller, true, target.getName());
        notifyState(target, true, caller.getName());
        syncDirectory();
    }

    void endCall(UUID playerId) {
        ActiveCall call = activeByPlayer.get(playerId);
        if (call == null) {
            cancelOutgoing(playerId);
            return;
        }
        activeByPlayer.remove(call.first);
        activeByPlayer.remove(call.second);
        restore(call.first, call.groupId, call.oldFirstGroup);
        restore(call.second, call.groupId, call.oldSecondGroup);
        Player first = Bukkit.getPlayer(call.first);
        Player second = Bukkit.getPlayer(call.second);
        if (first != null) notifyState(first, false, "");
        if (second != null) notifyState(second, false, "");
        syncDirectory();
    }

    void onQuit(UUID playerId) {
        pendingByTarget.remove(playerId);
        pendingByTarget.entrySet().removeIf(entry -> {
            if (!entry.getValue().caller.equals(playerId)) return false;
            Player target = Bukkit.getPlayer(entry.getKey());
            if (target != null) notifyState(target, false, "");
            return true;
        });
        endCall(playerId);
        dnd.remove(playerId);
        modded.remove(playerId);
        syncDirectory();
    }

    // ---------------------------------------------------------------- maintenance

    void tick() {
        long now = System.currentTimeMillis();
        boolean expired = false;
        Iterator<Map.Entry<UUID, PendingCall>> it = pendingByTarget.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PendingCall> entry = it.next();
            if (now - entry.getValue().createdMillis >= REQUEST_TIMEOUT_MILLIS) {
                Player caller = Bukkit.getPlayer(entry.getValue().caller);
                Player target = Bukkit.getPlayer(entry.getKey());
                if (caller != null) notifyState(caller, false, "");
                if (target != null) notifyState(target, false, "");
                it.remove();
                expired = true;
            }
        }
        if (expired) syncDirectory();
    }

    void shutdown() {
        for (UUID id : new HashSet<>(activeByPlayer.keySet())) endCall(id);
        pendingByTarget.clear();
        dnd.clear();
        modded.clear();
        voicechat = null;
    }

    // ---------------------------------------------------------------- directory

    void syncDirectory() {
        if (voicechat == null) return;
        byte[] payload = buildDirectory();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (modded.contains(player.getUniqueId())) send(player, Wire.DIRECTORY, payload);
        }
    }

    void sendDirectoryTo(Player player) {
        markModded(player);
        if (voicechat == null) return;
        send(player, Wire.DIRECTORY, buildDirectory());
    }

    private byte[] buildDirectory() {
        List<Wire.Entry> entries = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!modded.contains(id) || dnd.contains(id)) continue;
            if (activeByPlayer.containsKey(id) || pendingByTarget.containsKey(id)) continue;
            VoicechatConnection connection = voicechat.getConnectionOf(id);
            if (connection == null || !connection.isInstalled()) continue;
            entries.add(new Wire.Entry(id, player.getName()));
        }
        return Wire.directory(entries);
    }

    // ---------------------------------------------------------------- helpers

    private void cancelPendingFor(UUID targetId) {
        PendingCall pending = pendingByTarget.remove(targetId);
        if (pending == null) return;
        Player caller = Bukkit.getPlayer(pending.caller);
        Player target = Bukkit.getPlayer(targetId);
        if (caller != null) notifyState(caller, false, "");
        if (target != null) notifyState(target, false, "");
    }

    /** The caller hung up before anybody answered. */
    private void cancelOutgoing(UUID callerId) {
        for (Map.Entry<UUID, PendingCall> entry : pendingByTarget.entrySet()) {
            if (!entry.getValue().caller.equals(callerId)) continue;
            cancelPendingFor(entry.getKey());
            syncDirectory();
            return; // a player only ever has one request ringing
        }
    }

    private void restore(UUID playerId, UUID callGroupId, UUID oldGroupId) {
        if (voicechat == null) return;
        VoicechatConnection connection = voicechat.getConnectionOf(playerId);
        if (connection == null) return;
        // Somebody who joined another group during the call chose that group: leave them in it.
        Group current = connection.getGroup();
        if (current != null && !current.getId().equals(callGroupId)) return;
        Group oldGroup = oldGroupId == null ? null : voicechat.getGroup(oldGroupId);
        connection.setGroup(oldGroup);
    }

    private void notifyState(Player player, boolean active, String otherName) {
        send(player, Wire.CALL_STATE, Wire.callState(active, otherName));
    }

    private void send(Player player, String channel, byte[] data) {
        player.sendPluginMessage(plugin, channel, data);
    }

    private record PendingCall(UUID caller, long createdMillis) {}
    private record ActiveCall(UUID first, UUID second, UUID groupId, UUID oldFirstGroup, UUID oldSecondGroup) {}
}
