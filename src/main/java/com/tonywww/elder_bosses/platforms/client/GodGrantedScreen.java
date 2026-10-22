package com.tonywww.elder_bosses.platforms.client;

import com.tonywww.elder_bosses.item.GreatRune;
import com.tonywww.elder_bosses.platforms.menu.GodGrantedMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/** Animated, self-contained astral chamber; menu actions remain vanilla server-validated packets. */
public final class GodGrantedScreen extends AbstractContainerScreen<GodGrantedMenu> {
    private GreatRune selected;
    public GodGrantedScreen(GodGrantedMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 340; imageHeight = 228;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        var stored = menu.storedRunes();
        if (selected == null || !menu.stored(selected)) selected = stored.isEmpty() ? null : stored.get(0);
        double time = net.minecraft.Util.getMillis() / 1000.0;
        g.fillGradient(0, 0, width, height, 0xFF050912, 0xFF14100E);
        g.blit(com.tonywww.elder_bosses.platforms.PlatformResourceLocation.id("textures/gui/god_granted_background.png"),
                0, 0, width, height, 0.0F, 0.0F, 1536, 1024, 1536, 1024);
        g.fill(0, 0, width, height, 0x38030810);
        for (int i = 0; i < 46; i++) {
            int x = (int) ((i * 113.37 + Math.sin(time * .16 + i) * 9) % Math.max(1, width));
            int y = (int) ((height + i * 57.19 - (time * (2 + i % 4)) % height) % height);
            int alpha = (int) (30 + 45 * (.5 + .5 * Math.sin(time + i * 2.4)));
            g.fill(x, y, x + 1, y + 1, (alpha << 24) | 0xEBD3A0);
        }
        int x = leftPos, y = topPos;
        // Open corners leave the chamber painting visible between the floating controls.
        corners(g, x, y, imageWidth, imageHeight, 18, 0x887D653C);
        g.fillGradient(x + 120, y + 6, x + 220, y + 27, 0x50071018, 0x00071018);
        g.fill(x + 20, y + 26, x + 129, y + 27, 0x667D653C);
        g.fill(x + 211, y + 26, x + 320, y + 27, 0x667D653C);
        g.fill(x + 167, y + 25, x + 173, y + 26, 0xAACEAD68);
        g.fill(x + 169, y + 23, x + 171, y + 28, 0xAACEAD68);
        int cx = x + 170, cy = y + 82;
        int color = selected == null ? 0xC5B68A : selected.color();
        ring(g, cx, cy, 49, time * .07, 0x28C5B68A);
        ring(g, cx, cy, 44, -time * .09, 0x458C7850);
        ring(g, cx, cy, 37 + Math.sin(time * 1.8) * 1.5, time * .12, (0x70 << 24) | color);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + time * .10;
            int px = cx + (int) (Math.cos(a) * 48), py = cy + (int) (Math.sin(a) * 48);
            g.fill(px - 1, py - 2, px + 1, py + 2, 0xAAE5D1A0);
        }
        for (int i = 0; i < 18; i++) {
            double a = time * (.15 + i % 3 * .02) + i * 2.39;
            double r = 17 + i % 7 * 5;
            int px = cx + (int) (Math.cos(a) * r), py = cy + (int) (Math.sin(a) * r);
            g.fill(px - 1, py - 1, px + 2, py + 2, 0x0D000000 | color);
            g.fill(px, py, px + 1, py + 1, 0xAA000000 | color);
        }
        corners(g, cx - 16, cy - 16, 32, 32, 6, 0x887C6942);
        g.fill(cx - 9, cy - 9, cx + 9, cy + 9, 0x55080B11);
        frame(g, cx - 10, cy - 10, 20, 20, 0xFFCEAD68);
        for (int row = 0; row < stored.size(); row++) {
            var rune = stored.get(row);
            int ry = y + 41 + row * 29;
            boolean hover = mouseX >= x + 10 && mouseX < x + 112 && mouseY >= ry && mouseY < ry + 26;
            int tint = menu.active(rune) ? rune.color() : 0x736B59;
            boolean highlighted = rune == selected || hover;
            g.fillGradient(x + 10, ry, x + 112, ry + 26,
                    highlighted ? 0x70202932 : 0x4015191F, highlighted ? 0x28202932 : 0x0815191F);
            corners(g, x + 10, ry, 102, 26, 5, (menu.active(rune) ? 0xBB000000 : 0x66000000) | tint);
            if (menu.active(rune)) g.fill(x + 10, ry + 8, x + 12, ry + 18, 0xDD000000 | tint);
            g.renderItem(new ItemStack(rune.item()), x + 15, ry + 5);
            String name = Component.translatable("screen.elder_bosses.rune." + rune.id()).getString();
            g.drawString(font, name, x + 36, ry + 9, 0xEADBAF, true);
        }
        if (selected != null) {
            g.fillGradient(x + 226, y + 39, x + 329, y + 130, 0x60101620, 0x00101620);
            g.fill(x + 226, y + 47, x + 227, y + 116, 0x667D653C);
            g.fill(x + 237, y + 56, x + 317, y + 57, 0x447D653C);
        }
        for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++) {
            int sx = x + 89 + col * 18, sy = y + (row == 3 ? 199 : 141 + row * 18);
            g.fillGradient(sx + 1, sy + 1, sx + 17, sy + 17, 0x5505080B, 0x2805080B);
            corners(g, sx, sy, 18, 18, 3, 0x777B705A);
        }
        g.fillGradient(x + 139, y + 116, x + 202, y + 132, 0x44050910, 0x00050910);
        g.fill(x + 89, y + 135, x + 144, y + 136, 0x667D653C);
        g.fill(x + 196, y + 135, x + 251, y + 136, 0x667D653C);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(font, title, 170, 11, 0xF8DE94);
        g.drawCenteredString(font, Component.translatable("screen.elder_bosses.rune_arc.capacity", menu.activeCount(), menu.activeLimit()), 170, 120, 0xD9C894);
        if (selected != null) {
            g.drawCenteredString(font, Component.translatable("screen.elder_bosses.rune." + selected.id()), 277, 45, 0xF4D990);
            g.pose().pushPose();
            g.pose().translate(232, 61, 0);
            g.pose().scale(.8F, .8F, 1);
            g.drawWordWrap(font, com.tonywww.elder_bosses.platforms.item.PlatformGreatRuneItem.description(selected.id()), 0, 0, 115, 0xD5CBB7);
            g.pose().popPose();
        }
    }
    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            var rune = storedRuneAt(mouseX, mouseY);
            if (rune != null) {
                selected = rune;
                action(rune.ordinal());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
    private void action(int button) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
    private GreatRune storedRuneAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos, y = mouseY - topPos - 41;
        if (x < 10 || x >= 112 || y < 0 || y % 29 >= 26) return null;
        var stored = menu.storedRunes();
        int index = (int) (y / 29);
        return index < stored.size() ? stored.get(index) : null;
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial); renderTooltip(g, mouseX, mouseY);
        if (hoveredSlot == menu.slots.get(0) && !hoveredSlot.hasItem()) g.renderTooltip(font, Component.translatable("screen.elder_bosses.rune_arc.deposit"), mouseX, mouseY);
        var hoveredRune = storedRuneAt(mouseX, mouseY);
        if (hoveredRune != null && minecraft != null) {
            ItemStack stack = new ItemStack(hoveredRune.item());
            var tooltip = new ArrayList<>(getTooltipFromItem(minecraft, stack));
            boolean active = menu.active(hoveredRune);
            tooltip.add(Component.translatable(active ? "screen.elder_bosses.active" : "screen.elder_bosses.inactive")
                    .withStyle(style -> style.withColor(active ? hoveredRune.color() : 0xA39B8C)));
            g.renderTooltip(font, tooltip, stack.getTooltipImage(), mouseX, mouseY);
        }
    }
    private static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color); g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color); g.fill(x + w - 1, y, x + w, y + h, color);
    }
    private static void corners(GuiGraphics g, int x, int y, int w, int h, int length, int color) {
        for (int side = 0; side < 2; side++) {
            int sx = side == 0 ? x : x + w - length;
            g.fill(sx, y, sx + length, y + 1, color);
            g.fill(sx, y + h - 1, sx + length, y + h, color);
            int sy = side == 0 ? y : y + h - length;
            g.fill(x, sy, x + 1, sy + length, color);
            g.fill(x + w - 1, sy, x + w, sy + length, color);
        }
    }
    private static void ring(GuiGraphics g, int x, int y, double radius, double rotation, int color) {
        for (int i = 0; i < 100; i++) {
            double a = rotation + i * Math.PI / 50;
            int px = x + (int) (Math.cos(a) * radius), py = y + (int) (Math.sin(a) * radius);
            g.fill(px, py, px + 2, py + 2, color);
        }
    }
}
