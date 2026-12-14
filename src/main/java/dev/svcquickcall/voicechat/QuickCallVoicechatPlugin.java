package dev.svcquickcall.voicechat;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.PlayerConnectedEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import dev.svcquickcall.server.CallManager;

public final class QuickCallVoicechatPlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "svc-quickcall";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class,
                event -> CallManager.setVoicechat(event.getVoicechat()));
        registration.registerEvent(PlayerConnectedEvent.class,
                event -> CallManager.requestDirectorySync());
        registration.registerEvent(PlayerDisconnectedEvent.class,
                event -> CallManager.requestDirectorySync());
    }
}
