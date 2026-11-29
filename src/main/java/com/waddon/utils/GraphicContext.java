package com.waddon.utils;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.text.OrderedText;

public class GraphicContext {

    private final MatrixStack impl;
    private final TextRenderer font;
    
    public GraphicContext(MatrixStack impl) {
    this.impl = impl;
    this.font = MinecraftClient.getInstance().textRenderer;
    }
    
    public static GraphicContext of(MatrixStack p) {
    return new GraphicContext(p);
    }
    
    public MatrixStack asMinecraft() {
    return impl;
    }

    /* ==================== drawString ==================== */

    public int drawString(TextRenderer font, String str, int x, int y, int color, boolean shadow) {
        return font.draw(impl, str, (float) x, (float) y, color);
    }

    public int drawString(TextRenderer font, Text component, int x, int y, int color, boolean shadow) {
        return font.draw(impl, component, (float) x, (float) y, color);
    }

    public int drawString(TextRenderer font, OrderedText text, int x, int y, int color, boolean shadow) {
        return font.draw(impl, text, (float) x, (float) y, color);
    }

    /* ==================== drawCenteredString ==================== */

    public void drawCenteredString(TextRenderer font, Text text, int x, int y, int color) {
        drawString(font, text.getString(), x - font.getWidth(text) / 2, y, color, false);
    }

    public void drawCenteredString(TextRenderer font, String text, int x, int y, int color) {
        drawString(font, text, x - font.getWidth(text) / 2, y, color, false);
    }

    /* ==================== fill ==================== */

    public void fill(int minX, int minY, int maxX, int maxY, int color) {
        net.minecraft.client.gui.DrawableHelper.fill(impl, minX, minY, maxX, maxY, color);
    }

    /* ==================== blit ==================== */

    public void blit(Identifier texture, int x, int y, int uOffset, int vOffset, int uWidth, int vHeight, int textureWidth, int textureHeight) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, texture);
        net.minecraft.client.gui.DrawableHelper.drawTexture(impl, x, y, uOffset, vOffset, uWidth, vHeight, textureWidth, textureHeight);
    }

    public void blit(Identifier texture, int x, int y, int width, int height, int uOffset, int vOffset, int uWidth, int vHeight, int textureWidth, int textureHeight) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, texture);
        net.minecraft.client.gui.DrawableHelper.drawTexture(impl, x, y, width, height, uOffset, vOffset, uWidth, vHeight, textureWidth, textureHeight);
    }

    /* ==================== scissor ==================== */

    public void enableScissor(int minX, int minY, int maxX, int maxY) {
        net.minecraft.client.util.Window window = MinecraftClient.getInstance().getWindow();
        double scale = window.getScaleFactor();
        com.mojang.blaze3d.systems.RenderSystem.enableScissor(
        (int) (minX * scale),
        (int) (window.getHeight() - maxY * scale),
        (int) ((maxX - minX) * scale),
        (int) ((maxY - minY) * scale)
        );
    }

    public void disableScissor() {
        com.mojang.blaze3d.systems.RenderSystem.disableScissor();
    }

    /* ==================== pose ==================== */

    public MatrixStack pose() {
        return impl;
    }

    /* ==================== renderTooltip ==================== */

    public void renderTooltip(TextRenderer font, java.util.List<Text> components, int x, int y) {
        // renderTooltip not directly available in 1.18.2 utility context
    }

    /* ==================== fillGradient ==================== */

    public void fillGradient(int minX, int minY, int maxX, int maxY, int colorFrom, int colorTo) {
        // fillGradient not available as static in 1.18.2
    }
}

