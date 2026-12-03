package com.madriguera.client;

import com.madriguera.story.Cine;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Lo que va encima de la cinematica: bandas negras de cine que entran y salen, los subtitulos del guion en la banda de abajo,
 * el destello blanco de la transformacion y del impacto, y el fundido a negro del principio y del final.
 * Mientras esta abierta no se puede andar ni mirar; no se cierra con Esc ni pausa el juego.
 */
class CinematicScreen extends Screen {
    CinematicScreen() {
        super(Component.literal("Cinemática"));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // nada: se ve el mundo tal cual (sin el desenfoque de los menus)
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int w = this.width, h = this.height;
        float tt = Cinematic.t + pt;
        float in = Mth.clamp(tt / 24.0F, 0.0F, 1.0F), out = Mth.clamp((Cine.LEN - tt) / 24.0F, 0.0F, 1.0F);
        int bar = (int) (h * 0.13F * Math.min(in, out));
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        if (Cinematic.sub != null && Cinematic.subT > 0 && tt < Cine.LEN) {
            float a = Mth.clamp(Cinematic.subT / 20.0F, 0.0F, 1.0F);
            List<FormattedCharSequence> lines = this.font.split(Component.literal(Cinematic.sub).withStyle(ChatFormatting.ITALIC), (int) (w * 0.72F));
            int y = h - Math.max(bar, 14 + lines.size() * 10) + 6;
            int color = ((int) (a * 255) << 24) | 0xE8E2D6;
            for (FormattedCharSequence line : lines) {
                g.drawCenteredString(this.font, line, w / 2, y, color);
                y += 10;
            }
        }
        if (Cinematic.flash > 0.01F) {
            g.fill(0, 0, w, h, ((int) (Math.min(1.0F, Cinematic.flash) * 255) << 24) | 0xFFFFFF);
        }
        float black = tt < 26 ? 1.0F - tt / 26.0F : tt > Cine.LEN - 24 && tt < Cine.LEN ? (tt - (Cine.LEN - 24)) / 24.0F
            : tt >= Cine.LEN ? 1.0F - (tt - Cine.LEN) / 24.0F : 0.0F;
        if (black > 0.003F) {
            g.fill(0, 0, w, h, ((int) (Mth.clamp(black, 0.0F, 1.0F) * 255) << 24));
        }
    }

    @Override
    public void tick() {
        if (!Cinematic.active) {
            this.onClose();
        }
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
