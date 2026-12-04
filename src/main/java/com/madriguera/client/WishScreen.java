package com.madriguera.client;

import com.madriguera.story.Script;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Nacar te pide un deseo: una ventana en mitad de la pantalla, en los colores del mar, con lo que dice y tu deseo.
 * No se cierra con Esc (como la confesion de Nerea): el guion espera. El boton manda «/madriguera deseo» (sin permisos).
 */
public class WishScreen extends Screen {
    private static final int W = 300, H = 160;
    private MultiLineLabel quote = MultiLineLabel.EMPTY, wish = MultiLineLabel.EMPTY;

    public WishScreen() {
        super(Component.literal("Nácar"));
    }

    @Override
    protected void init() {
        int x = (this.width - W) / 2, y = (this.height - H) / 2;
        this.quote = MultiLineLabel.create(this.font, Component.literal("«" + Script.WISH_QUOTE + "»").withStyle(ChatFormatting.ITALIC), W - 30);
        this.wish = MultiLineLabel.create(this.font, Component.literal(Script.WISH), W - 60);
        this.addRenderableWidget(Button.builder(Component.literal("Pedir el deseo").withStyle(ChatFormatting.AQUA), b -> answer())
            .bounds(x + W / 2 - 70, y + H - 30, 140, 20).build());
    }

    private void answer() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("madriguera deseo");
        }
        this.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0x30000814, 0x80001020);
        int x = (this.width - W) / 2, y = (this.height - H) / 2;
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF3FC7C2);
        g.fill(x, y, x + W, y + H, 0xE8061A22);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int y = (this.height - H) / 2;
        g.drawCenteredString(this.font, Component.literal("Nácar").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), this.width / 2, y + 10, 0xFFFFFF);
        this.quote.renderCentered(g, this.width / 2, y + 28, 10, 0xFFD8F4F2);
        g.drawCenteredString(this.font, Component.literal("Tu deseo:").withStyle(ChatFormatting.GRAY), this.width / 2, y + 72, 0xAAAAAA);
        this.wish.renderCentered(g, this.width / 2, y + 86, 10, 0xFFFFF3C4);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
