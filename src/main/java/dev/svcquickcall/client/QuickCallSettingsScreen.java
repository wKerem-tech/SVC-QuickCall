package dev.svcquickcall.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;

public final class QuickCallSettingsScreen extends Screen {
    private final Screen parent;
    private ButtonWidget dndButton;
    private ButtonWidget notificationButton;
    private ButtonWidget ringtoneButton;
    private ButtonWidget chooseButton;
    private ButtonWidget testButton;
    private String status = "";

    public QuickCallSettingsScreen(Screen parent) {
        super(Text.literal("SVC QuickCall Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - 100;
        int y = height / 2 - 62;

        dndButton = addDrawableChild(ButtonWidget.builder(dndLabel(), button -> {
            QuickCallSettings.setDnd(!QuickCallSettings.dnd());
            syncDnd();
            refreshLabels();
        }).dimensions(left, y, 200, 20).build());

        notificationButton = addDrawableChild(ButtonWidget.builder(notificationLabel(), button -> {
            QuickCallSettings.setNotifications(!QuickCallSettings.notifications());
            refreshLabels();
        }).dimensions(left, y + 25, 200, 20).build());

        ringtoneButton = addDrawableChild(ButtonWidget.builder(ringtoneLabel(), button -> {
            QuickCallSettings.setRingtone(!QuickCallSettings.ringtone());
            refreshLabels();
        }).dimensions(left, y + 50, 200, 20).build());

        chooseButton = addDrawableChild(ButtonWidget.builder(chooseLabel(), button -> chooseFile())
                .dimensions(left, y + 75, 130, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), button -> {
            RingtonePlayer.resetToDefault();
            status = "Default ringtone restored";
            refreshLabels();
        }).dimensions(left + 135, y + 75, 65, 20).build());

        testButton = addDrawableChild(ButtonWidget.builder(testLabel(), button -> {
            if (RingtonePlayer.isPlaying()) RingtonePlayer.stop();
            else RingtonePlayer.start(15_000L);
            refreshLabels();
        }).dimensions(left, y + 100, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> {
            RingtonePlayer.stop();
            MinecraftClient.getInstance().setScreen(parent);
        }).dimensions(left, y + 130, 200, 20).build());
    }

    private Text dndLabel() {
        return Text.literal("Do Not Disturb: " + (QuickCallSettings.dnd() ? "ON" : "OFF"));
    }

    private Text notificationLabel() {
        return Text.literal("Incoming notifications: " + (QuickCallSettings.notifications() ? "ON" : "OFF"));
    }

    private Text ringtoneLabel() {
        return Text.literal("Ringtone: " + (QuickCallSettings.ringtone() ? "ON" : "OFF"));
    }

    private Text chooseLabel() {
        return Text.literal(RingtonePlayer.hasCustom() ? "Ringtone: custom MP3..." : "Choose MP3 ringtone...");
    }

    private Text testLabel() {
        return Text.literal(RingtonePlayer.isPlaying() ? "Stop test" : "Test ringtone");
    }

    private void chooseFile() {
        String picked;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.mp3"));
            filters.flip();
            picked = TinyFileDialogs.tinyfd_openFileDialog("Choose ringtone (MP3)", null, filters, "MP3 audio", false);
        } catch (Throwable t) {
            status = "File dialog unavailable";
            return;
        }
        if (picked == null || picked.isBlank()) return;
        String error = RingtonePlayer.installCustom(Path.of(picked));
        status = error == null ? "Ringtone set: " + Path.of(picked).getFileName() : error;
        refreshLabels();
    }

    private void refreshLabels() {
        chooseButton.setMessage(chooseLabel());
        testButton.setMessage(testLabel());
        dndButton.setMessage(dndLabel());
        notificationButton.setMessage(notificationLabel());
        ringtoneButton.setMessage(ringtoneLabel());
    }

    private void syncDnd() {
        ClientCallState.setDndFromSettings(QuickCallSettings.dnd());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        testButton.setMessage(testLabel());
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 90, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        if (!status.isEmpty())
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(status), width / 2, height / 2 + 92, 0xFFAAAAAA);
    }
}
