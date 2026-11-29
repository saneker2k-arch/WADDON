package com.waddon.extraConfig;

import com.waddon.mappings.LocalComponent;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class ConfigRow extends ClickableWidget {

    private final ClickableWidget field;

    public ConfigRow(
            int x, int y, int w, int h,
            Text title,
            ClickableWidget field
    ) {
        super(x, y, w, h, title);
        this.field = field;
    }

    public static ConfigRow fromLocal(
            int x, int y, int w, int h,
            LocalComponent title,
            ClickableWidget field
    ) {
        return new ConfigRow(x, y, w, h, title.getRaw(), field);
    }

    @Override
    public void renderButton(net.minecraft.client.util.math.MatrixStack poseStack, int mouseX, int mouseY, float partial) {
    net.minecraft.client.MinecraftClient.getInstance().textRenderer.draw(poseStack, getMessage(), (float) getX(), (float) (getY() + (height - 8) / 2), 0xFFFFFF);
    field.render(poseStack, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(double x, double y, int btn) {
        return field.mouseClicked(x, y, btn);
    }

    @Override
    public void setX(int x) {
        int delta = x - getX();
        super.setX(x);
        if (delta != 0) field.setX(field.getX() + delta);
    }

    @Override
    public void setY(int y) {
        int delta = y - getY();
        super.setY(y);
        if (delta != 0) field.setY(field.getY() + delta);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder narration) {
    }

}
