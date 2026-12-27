package dev.svcquickcall.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class PlayerPickerScreen extends Screen {
    private final Screen parent;
    private boolean requested;
    private boolean hasEntries;
    public PlayerPickerScreen(Screen parent) {
        super(Text.literal("Call a player"));
        this.parent = parent;
    }

    /** Called when a new directory arrives while this screen is open. */
    void refresh() {
        clearAndInit();
    }

    @Override
    protected void init() {
        if (!requested) {
            requested = true;
            ClientCallState.requestDirectory();
        }
        int y = this.height / 4;
        boolean any = false;
        for (var player : ClientCallState.directory()) {
            if (MinecraftClient.getInstance().player == null
                    || player.uuid().equals(MinecraftClient.getInstance().player.getUuid())) continue;
            any = true;
            addDrawableChild(ButtonWidget.builder(Text.literal(player.name()), button -> {
                ClientCallState.request(player.uuid(), player.name());
                MinecraftClient.getInstance().setScreen(parent);
            }).dimensions(this.width / 2 - 100, y, 200, 20).build());
            y += 24;
            if (y > this.height - 40) break;
        }
        hasEntries = any;
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> MinecraftClient.getInstance().setScreen(parent))
                .dimensions(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 24, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        if (!hasEntries) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("No one available (others need QuickCall + Voice Chat, and DND off)"),
                    width / 2, height / 4, 0xFFAAAAAA);
        }
    }
}
