package com.waddon.extraConfig;

import com.waddon.mappings.ComponentHelper;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.List;

public class CompoundWidget extends ClickableWidget {

    private final List<ClickableWidget> children;

    public CompoundWidget(ClickableWidget... widgets) {
        super(widgets[0].getX(), widgets[0].getY(), calcWidth(widgets), widgets[0].getHeight(), Text.empty());
        this.children = Arrays.asList(widgets);
    }

    @Override
    public void renderButton(net.minecraft.client.util.math.MatrixStack poseStack, int mouseX, int mouseY, float partial) {
    for (ClickableWidget w : children) {
    if (w.visible) {
    w.render(poseStack, mouseX, mouseY, partial);
    }
    }
    }

    @Override
    public boolean mouseClicked(double x, double y, int btn) {
        for (ClickableWidget w : children) {
            if (w.mouseClicked(x, y, btn)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double x, double y, int btn, double dx, double dy) {
        for (ClickableWidget w : children) {
            if (w.mouseDragged(x, y, btn, dx, dy)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int sc, int mod) {
        for (ClickableWidget w : children) {
            if (w.keyPressed(key, sc, mod)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder narration) {
    }

    private static int calcWidth(ClickableWidget[] ws) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        for (ClickableWidget w : ws) {
            minX = Math.min(minX, w.getX());
            maxX = Math.max(maxX, w.getX() + w.getWidth());
        }
        return maxX - minX;
    }
}

