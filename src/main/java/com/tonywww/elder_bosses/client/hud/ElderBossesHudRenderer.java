package com.tonywww.elder_bosses.client.hud;

import com.tonywww.elder_bosses.client.ClientMountedTrials;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ElderBossesHudRenderer {
    private static final int ROT_EMPTY_COLOR = 0xB0433626;
    private static final int ROT_FILL_COLOR = 0xFF9D2D2C;
    private static final int ROT_HIGHLIGHT_COLOR = 0xFFE16343;
    private static final int ROT_CORE_COLOR = 0xFF1A1517;
    private static final int ROT_TIMER_COLOR = 0xFFD2B978;
    private static final int STAGGER_BACKGROUND_COLOR = 0xC0433626;
    private static final int STAGGER_FILL_COLOR = 0xFFD2B978;
    private static final int STAGGER_TICK_COLOR = 0xFF9A7B49;
    private static final int STAGGER_PROTECTED_COLOR = 0xFF8ECAFF;
    private static final int FIRST_BAR_Y = 12;
    private static final int STAGGER_OFFSET = 7;
    private static int snapshotBarY = FIRST_BAR_Y;
    private static final int SUBTITLE_BACKGROUND_COLOR = 0xA01A1517;
    private static final int SUBTITLE_TEXT_COLOR = 0xD9D0B5;
    private static final int BOSS_BAR_WIDTH = 182;
    private static final int SUBTITLE_MAX_WIDTH = 320;
    private static final int ROT_WIDTH = 182;
    private static final int ROT_HEIGHT = 20;
    private static final int FROST_WIDTH = 132;
    private static final int METER_GAP = 12;
    private static final Component FROST_LABEL = Component.translatable("hud.elder_bosses.frost_buildup");

    private ElderBossesHudRenderer() {
    }

    /** Each knight follows its own vanilla bar. Keep the other bosses' shared HUD off those rows. */
    public static void renderKnightStagger(GuiGraphics graphics, int x, int y, int increment,
                                           float ratio, boolean protectedFromStagger) {
        if (snapshotBarY == y) snapshotBarY += increment;
        int width = Math.min(BOSS_BAR_WIDTH, graphics.guiWidth() - 24);
        renderStagger(graphics, x + (BOSS_BAR_WIDTH - width) / 2, y + STAGGER_OFFSET, width,
                ElderBossesHudModel.StaggerMeter.visible(ratio), protectedFromStagger);
    }

    public static void render(
            GuiGraphics graphics,
            int screenWidth,
            int screenHeight,
            long gameTime
    ) {
        int barY = snapshotBarY;
        snapshotBarY = FIRST_BAR_Y;
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }

        ElderBossesHudModel model = ElderBossesHudModel.capture(gameTime);
        int width = Math.min(BOSS_BAR_WIDTH, screenWidth - 24);
        renderStagger(graphics, (screenWidth - width) / 2, barY + STAGGER_OFFSET, width, model.stagger(), false);
        int meterTop = renderMeters(graphics, screenWidth, screenHeight, model.rot(), ClientMountedTrials.frostProgress());
        renderSubtitle(graphics, screenWidth, screenHeight, model.subtitle(), meterTop);
        MountedThreat threat = ClientMountedTrials.threat();
        if (threat != null) threat.render(graphics, screenWidth, screenHeight);
    }

    private static void renderStagger(
            GuiGraphics graphics,
            int x, int y, int width,
            ElderBossesHudModel.StaggerMeter meter,
            boolean protectedFromStagger
    ) {
        if (!meter.visible() || width < 40) {
            return;
        }

        graphics.fill(x, y, x + width, y + 3, STAGGER_BACKGROUND_COLOR);
        int fillWidth = (int) Math.round((width - 2) * meter.ratio());
        if (fillWidth > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + fillWidth, y + 2, STAGGER_FILL_COLOR);
        }
        for (int index = 1; index < 4; index++) {
            int tickX = x + width * index / 4;
            graphics.fill(tickX, y + 1, tickX + 1, y + 2,
                    protectedFromStagger ? STAGGER_PROTECTED_COLOR : STAGGER_TICK_COLOR);
        }
    }

    /** Share one row where both titles fit, reserving the space above it for dialogue. */
    private static int renderMeters(GuiGraphics graphics, int screenWidth, int screenHeight,
                                    ElderBossesHudModel.RotMeter rot, float frost) {
        boolean showRot = rot.visible() && screenWidth >= ROT_WIDTH + 8 && screenHeight >= ROT_HEIGHT + 8;
        boolean showFrost = frost > 0 && screenWidth >= 132 && screenHeight >= 144;
        if (!showRot && !showFrost) return screenHeight;

        int rotWidth = Math.min(ROT_WIDTH, screenWidth - 24);
        int frostWidth = Math.min(FROST_WIDTH, screenWidth - 24);
        int rotX = (screenWidth - rotWidth) / 2;
        int frostX = (screenWidth - frostWidth) / 2;
        int y = Math.max(14, screenHeight - (showFrost ? 80 : 76));
        int frostY = y;
        if (showRot && showFrost) {
            int available = screenWidth - 24 - METER_GAP;
            if (available >= 216) {
                frostWidth = Math.min(frostWidth, available / 2);
                rotWidth = Math.min(rotWidth, available - frostWidth);
                rotX = (screenWidth - rotWidth - METER_GAP - frostWidth) / 2;
                frostX = rotX + rotWidth + METER_GAP;
            } else {
                frostY -= 24;
            }
        }
        if (showRot) renderRot(graphics, rotX, y, rotWidth, rot);
        if (showFrost) renderFrost(graphics, frostX, frostY, frostWidth, frost);
        return frostY - 11;
    }

    private static void renderRot(GuiGraphics graphics, int x, int y, int width,
                                  ElderBossesHudModel.RotMeter meter) {
        double ratio = meter.active() ? meter.activeRemainingRatio() : meter.buildupRatio();
        int fill = (int) Math.round((width - 4) * ratio);
        graphics.fill(x - 1, y - 1, x + width + 1, y + 9, 0xE0100B10);
        graphics.fill(x, y, x + width, y + 8, 0xFFB09272);
        graphics.fill(x + 1, y + 1, x + width - 1, y + 7, 0xF0301820);
        if (fill > 0) {
            int color = meter.active() ? 0xFFE65032 : ROT_FILL_COLOR;
            graphics.fill(x + 2, y + 2, x + 2 + fill, y + 6, color);
            graphics.fill(x + 2, y + 2, x + 2 + fill, y + 3, 0xFFFFAD63);
            graphics.fill(x + Math.max(2, fill), y + 1, x + 2 + fill, y + 7, 0xFFFFD5A6);
        }
        graphics.drawString(Minecraft.getInstance().font,
                Component.translatable(meter.active() ? "hud.elder_bosses.rot_active" : "hud.elder_bosses.rot_buildup"),
                x, y - 11, meter.active() ? 0xFFFF9472 : 0xFFE9C7B0, true);
    }

    private static void renderFrost(GuiGraphics graphics, int x, int y, int width, float ratio) {
        // Stepped ice frame, pale upper edge and a one-pixel glint at the advancing tip.
        int tip = x + 2 + Math.max(1, Math.round((width - 4) * ratio));
        graphics.fill(x - 1, y, x + width + 1, y + 8, 0xE008111D);
        graphics.fill(x, y - 1, x + width, y + 9, 0xE008111D);
        graphics.fill(x, y + 1, x + width, y + 7, 0xFF6495AF);
        graphics.fill(x + 1, y, x + width - 1, y + 8, 0xFF85B1CA);
        graphics.fill(x + 1, y + 1, x + width - 1, y + 7, 0xFF13283D);
        graphics.fill(x + 2, y + 2, tip, y + 6, 0xFF429ED4);
        graphics.fill(x + 2, y + 2, tip, y + 3, 0xFFA7EDFF);
        graphics.fill(tip - 1, y + 1, tip, y + 7, 0xFFF0FDFF);

        int cy = y - 8;
        graphics.fill(x + 4, cy - 4, x + 5, cy + 5, 0xFFE6FBFF);
        graphics.fill(x, cy, x + 9, cy + 1, 0xFFE6FBFF);
        for (int side = -1; side <= 1; side += 2) {
            graphics.fill(x + 2, cy + 2 * side, x + 3, cy + 2 * side + 1, 0xFF8FDFFF);
            graphics.fill(x + 6, cy + 2 * side, x + 7, cy + 2 * side + 1, 0xFF8FDFFF);
        }
        graphics.drawString(Minecraft.getInstance().font, FROST_LABEL, x + 12, y - 11, 0xFFC5F0FF, true);
    }

    private static void renderSubtitle(
            GuiGraphics graphics,
            int screenWidth,
            int screenHeight,
            ElderBossesHudModel.Subtitle subtitle,
            int meterTop
    ) {
        int maxWidth = Math.min(SUBTITLE_MAX_WIDTH, screenWidth - 32);
        if (!subtitle.visible() || maxWidth < 40 || screenHeight < 80) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        Component text = Component.translatable(subtitle.speakerLanguageKey())
                .append(Component.literal(": "))
                .append(Component.translatable(subtitle.textLanguageKey()));
        List<FormattedCharSequence> lines = font.split(text, maxWidth - 12);
        int lineHeight = font.lineHeight + 2;
        int totalHeight = lines.size() * lineHeight + 8;
        int baseY = Math.min(screenHeight - 86, Math.max(30, screenHeight * 7 / 10));
        int y = baseY - totalHeight / 2;
        if (y + totalHeight > meterTop) {
            y = meterTop - totalHeight;
            if (y - 4 < screenHeight / 2 + 10) {
                y = Math.max(30, screenHeight / 2 - 10 - totalHeight);
            }
        }
        int alpha = (int) Math.round(255.0 * subtitle.opacity());
        int background = alpha << 24 | SUBTITLE_BACKGROUND_COLOR & 0x00FFFFFF;
        int color = alpha << 24 | SUBTITLE_TEXT_COLOR;

        int widestLine = 0;
        for (FormattedCharSequence line : lines) {
            widestLine = Math.max(widestLine, font.width(line));
        }
        int left = (screenWidth - widestLine) / 2 - 6;
        graphics.fill(left, y - 4, left + widestLine + 12, y + totalHeight - 4, background);

        for (FormattedCharSequence line : lines) {
            int x = (screenWidth - font.width(line)) / 2;
            graphics.drawString(font, line, x, y, color, true);
            y += lineHeight;
        }
    }
}
