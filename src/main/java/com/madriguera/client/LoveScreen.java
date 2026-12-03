package com.madriguera.client;

import com.madriguera.story.Script;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * La confesion de Nerea en el barco varado: una ventana en mitad de la pantalla con lo que te dice y dos respuestas.
 * El fondo apenas se oscurece (sigues viendola delante). No se cierra con Esc: hay que contestar.
 * Cada boton manda el comando sin permisos «/madriguera corazon si|no».
 */
public class LoveScreen extends Screen {
    private static final int W = 300, H = 150;
    private MultiLineLabel quote = MultiLineLabel.EMPTY;

    public LoveScreen() {
        super(Component.literal("Nerea"));
    }

    @Override
    protected void init() {
        int x = (this.width - W) / 2, y = (this.height - H) / 2;
        this.quote = MultiLineLabel.create(this.font, Component.literal("«" + Script.LOVE_QUOTE + "»").withStyle(ChatFormatting.ITALIC), W - 30);
        this.addRenderableWidget(Button.builder(Component.literal(Script.LOVE_YES).withStyle(ChatFormatting.RED), b -> answer("si"))
            .bounds(x + 16, y + H - 32, 128, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal(Script.LOVE_NO), b -> answer("no"))
            .bounds(x + W - 144, y + H - 32, 128, 20).build());
    }

    private void answer(String what) {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.sendCommand("madriguera corazon " + what);
        }
        this.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0x30000000, 0x70100008);
        int x = (this.width - W) / 2, y = (this.height - H) / 2; // el panel, antes que los botones
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF8A2A2E);
        g.fill(x, y, x + W, y + H, 0xE81A1012);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); // fondo + botones
        int y = (this.height - H) / 2;
        g.drawCenteredString(this.font, Component.literal("Nerea").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), this.width / 2, y + 10, 0xFFFFFF);
        this.quote.renderCentered(g, this.width / 2, y + 28, 10, 0xFFEEE4DA);
        g.drawCenteredString(this.font, Component.literal("¿Qué le dices?").withStyle(ChatFormatting.GRAY), this.width / 2, y + H - 46, 0xAAAAAA);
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
