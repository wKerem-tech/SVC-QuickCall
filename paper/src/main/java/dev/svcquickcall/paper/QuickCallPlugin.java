package dev.svcquickcall.paper;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Paper companion for the SVC QuickCall Fabric client mod. Speaks the same packets as the Fabric server mod,
 * so clients cannot tell the two apart. Voice is carried by Simple Voice Chat's private groups.
 */
public final class QuickCallPlugin extends JavaPlugin implements Listener, PluginMessageListener {
    private static final List<String> INCOMING = List.of(
            Wire.CALL_REQUEST, Wire.CALL_RESPONSE, Wire.CALL_END, Wire.TOGGLE_DND, Wire.DIRECTORY_REQUEST);
    private static final List<String> OUTGOING = List.of(Wire.DIRECTORY, Wire.INCOMING, Wire.CALL_STATE);

    private CallManager calls;

    CallManager calls() {
        return calls;
    }

    @Override
    public void onEnable() {
        BukkitVoicechatService service = getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) {
            getLogger().severe("Simple Voice Chat was not found. SVC QuickCall needs it on the server.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        calls = new CallManager(this);
        service.registerPlugin(new QuickCallVoicechat(this));

        Messenger messenger = getServer().getMessenger();
        for (String channel : INCOMING) messenger.registerIncomingPluginChannel(this, channel, this);
        for (String channel : OUTGOING) messenger.registerOutgoingPluginChannel(this, channel);

        getServer().getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, calls::tick, 20L, 20L);
        getLogger().info("SVC QuickCall (Paper) enabled");
    }

    @Override
    public void onDisable() {
        if (calls != null) calls.shutdown();
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        calls.onQuit(event.getPlayer().getUniqueId());
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        try {
            ByteBuffer in = ByteBuffer.wrap(message);
            switch (channel) {
                case Wire.CALL_REQUEST -> calls.request(player, Wire.readUuid(in));
                case Wire.CALL_RESPONSE -> {
                    UUID caller = Wire.readUuid(in);
                    calls.respond(player, caller, Wire.readBoolean(in));
                }
                case Wire.CALL_END -> {
                    calls.markModded(player);
                    calls.endCall(player.getUniqueId());
                }
                case Wire.TOGGLE_DND -> calls.setDnd(player, Wire.readBoolean(in));
                case Wire.DIRECTORY_REQUEST -> calls.sendDirectoryTo(player);
                default -> { }
            }
        } catch (RuntimeException e) {
            getLogger().log(Level.FINE, "Ignoring malformed QuickCall packet on " + channel, e);
        }
    }
}
