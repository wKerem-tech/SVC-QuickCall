package dev.svcquickcall.client;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Adds the QuickCall buttons to Simple Voice Chat's V menu. */
final class VoiceChatButtons {
    private static final String SCREEN_CLASS = "de.maxhenkel.voicechat.gui.VoiceChatScreen";

    private VoiceChatButtons() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!screen.getClass().getName().equals(SCREEN_CLASS)) return;
            int center = width / 2;
            int top = height / 2 + 54;

            ButtonWidget call = ButtonWidget.builder(callLabel(), button -> {
                if (ClientCallState.inCall() || ClientCallState.outgoingName() != null) ClientCallState.hangUp();
                else client.setScreen(new PlayerPickerScreen(screen));
            }).dimensions(center - 102, top, 100, 20).build();
            ButtonWidget dnd = ButtonWidget.builder(dndLabel(), button -> ClientCallState.toggleDnd())
                    .dimensions(center + 2, top, 100, 20).build();
            ButtonWidget settings = ButtonWidget.builder(Text.literal("QuickCall Settings"),
                    button -> client.setScreen(new QuickCallSettingsScreen(screen)))
                    .dimensions(center - 100, top + 24, 200, 20).build();

            Screens.getButtons(screen).add(call);
            Screens.getButtons(screen).add(dnd);
            Screens.getButtons(screen).add(settings);
            ScreenEvents.afterTick(screen).register(ticked -> {
                call.setMessage(callLabel());
                dnd.setMessage(dndLabel());
            });
        });
    }

    private static Text callLabel() {
        if (ClientCallState.inCall()) return Text.literal("Hang Up");
        return Text.literal(ClientCallState.outgoingName() != null ? "Cancel Call" : "Call");
    }

    private static Text dndLabel() {
        return Text.literal("Calls: " + (ClientCallState.dnd() ? "OFF" : "ON"));
    }
}
