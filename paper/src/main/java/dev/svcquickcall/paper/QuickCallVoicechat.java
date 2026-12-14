package dev.svcquickcall.paper;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.PlayerConnectedEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import org.bukkit.Bukkit;

/** Hooks into Simple Voice Chat's plugin API. Events arrive on SVC threads, so work is moved to the main thread. */
final class QuickCallVoicechat implements VoicechatPlugin {
    private final QuickCallPlugin plugin;

    QuickCallVoicechat(QuickCallPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getPluginId() {
        return "svc-quickcall";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, event -> {
            var api = event.getVoicechat();
            Bukkit.getScheduler().runTask(plugin, () -> plugin.calls().setVoicechat(api));
        });
        registration.registerEvent(VoicechatServerStoppedEvent.class, event ->
                Bukkit.getScheduler().runTask(plugin, () -> plugin.calls().setVoicechat(null)));
        registration.registerEvent(PlayerConnectedEvent.class, event ->
                Bukkit.getScheduler().runTask(plugin, () -> plugin.calls().syncDirectory()));
        registration.registerEvent(PlayerDisconnectedEvent.class, event ->
                Bukkit.getScheduler().runTask(plugin, () -> plugin.calls().syncDirectory()));
    }
}
