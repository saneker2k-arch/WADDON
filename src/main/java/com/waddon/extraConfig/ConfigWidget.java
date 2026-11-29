package com.waddon.extraConfig;

import com.waddon.mappings.ComponentHelper;
import com.waddon.mappings.LocalComponent;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class ConfigWidget extends ClickableWidget {

    private final List<ClickableWidget> children = new ArrayList<>();
    private final int labelWidth;

    public ConfigWidget(
            int x,
            int y,
            int width,
            int height,
            int labelWidth,
            Text title,
            ClickableWidget... widgets
    ) {
        super(x, y, width, height, title);
        this.labelWidth = labelWidth;
        for (ClickableWidget w : widgets) {
            this.children.add(w);
        }
    }

    public static ConfigWidget fromLocal(
            int x,
            int y,
            int width,
            int height,
            int labelWidth,
            LocalComponent title,
            ClickableWidget... widgets
    ) {
        return new ConfigWidget(x, y, width, height, labelWidth, title.getRaw(), widgets);
    }

    /* ================== 事件转发 ================== */

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !active) {
            return false;
        }
        return forwardToChildren(widget -> {
            if (widget.mouseClicked(mouseX, mouseY, button)) {
                syncFocus(widget);
                return true;
            }
            return false;
        });
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!visible || !active) {
            return false;
        }
        return forwardToChildren(w -> w.mouseReleased(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (!visible || !active) {
            return false;
        }
        return forwardToChildren(w -> w.mouseDragged(mouseX, mouseY, button, dx, dy));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!visible || !active) {
            return false;
        }
        return forwardToChildren(w -> w.isFocused() && w.keyPressed(keyCode, scanCode, modifiers));
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (!visible || !active) {
            return false;
        }
        return forwardToChildren(w -> w.isFocused() && w.charTyped(codePoint, modifiers));
    }

    /* ================== 渲染 ================== */

    @Override
    public void renderButton(net.minecraft.client.util.math.MatrixStack poseStack, int mouseX, int mouseY, float partialTick) {
    var font = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
    int maxWidth = Math.max(0, labelWidth - 4);
    String label = maxWidth > 0
    ? font.trimToWidth(getMessage().getString(), maxWidth)
    : getMessage().getString();
    int textY = getY() + (height - 8) / 2;
    font.draw(poseStack, label, (float) getX(), (float) textY, 0x202020);
    for (ClickableWidget w : children) {
    w.render(poseStack, mouseX, mouseY, partialTick);
    }
    }

    @Override
    public void setX(int x) {
        int delta = x - getX();
        super.setX(x);
        if (delta != 0) {
            for (ClickableWidget w : children) {
                w.setX(w.getX() + delta);
            }
        }
    }

    @Override
    public void setY(int y) {
        int delta = y - getY();
        super.setY(y);
        if (delta != 0) {
            for (ClickableWidget w : children) {
                w.setY(w.getY() + delta);
            }
        }
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder narration) {
    }

    /**
     * 统一处理子控件事件转发，减少重复代码�?
     */
    private boolean forwardToChildren(java.util.function.Predicate<ClickableWidget> handler) {
        for (ClickableWidget w : children) {
            if (handler.test(w)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 控制同一行配置控件的焦点互斥�?
     */
    private void syncFocus(ClickableWidget focused) {
        for (ClickableWidget other : children) {
            if (other == focused && other != null) { try { java.lang.reflect.Method m = ClickableWidget.class.getDeclaredMethod("setFocused", boolean.class); m.setAccessible(true); m.invoke(other, true); } catch (Exception ignored) {} }
        }
    }
}
