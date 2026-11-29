package com.waddon.extraConfig;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/**
 * The control for a number with the buttons "-" and "+" (it used to be a slider, a slider is not precise enough and is hard to hit).
 * One click changes the value by 1, by 5 while Shift is held and by 0.01 while Ctrl is held, and if the button is held the value keeps changing.
 * The name and the methods are the same as the slider had, so the screens that use it did not have to change.
 */
public class SliderWidget extends ClickableWidget {

	private static final long REPEAT_DELAY_MILLIS = 400;
	private static final long REPEAT_INTERVAL_MILLIS = 70;

	private final float min;
	private final float max;
	private final float step;
	private float value;
	private final Consumer<Float> onChanged;

	// -1: the left button is held, 1: the right button is held, 0: none
	private int heldDirection;
	private long heldSince;
	private long lastRepeat;

	public SliderWidget(
			int x, int y, int width, int height,
			Text title,
			float initial,
			float min, float max, float step,
			Consumer<Float> onChanged
	) {
		super(x, y, width, height, title);
		this.min = min;
		this.max = max;
		this.step = step;
		this.value = clamp(initial);
		this.onChanged = onChanged;
	}

	/**
	 * Sets the value without telling the owner (it is the owner who changed it).
	 */
	public void setExternal(float v) {
		// The value that the owner gives is kept as it is (it can have more digits than the buttons make)
		this.value = clamp(v);
	}

	/**
	 * The step of one click: 1, 5 while Shift is held, 0.01 while Ctrl is held.
	 */
	private static float stepAmount() {
		if (Screen.hasControlDown()) {
			return 0.01F;
		}
		return Screen.hasShiftDown() ? 5F : 1F;
	}

	public float getValue() {
		return value;
	}

	private int buttonWidth() {
		return Math.max(12, Math.min(20, width / 4));
	}

	private void change(int direction) {
		final float newValue = snap(value + direction * stepAmount());
		if (newValue != value) {
			value = newValue;
			onChanged.accept(newValue);
		}
	}

	@Override
	public void renderButton(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		if (heldDirection != 0) {
			final long now = System.currentTimeMillis();
			if (now - heldSince > REPEAT_DELAY_MILLIS && now - lastRepeat > REPEAT_INTERVAL_MILLIS) {
				lastRepeat = now;
				change(heldDirection);
			}
		}

		final TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
		final int buttonWidth = buttonWidth();
		final int x = getX();
		final int y = getY();
		drawButton(matrices, textRenderer, x, y, buttonWidth, "-", value > min && active, isInside(mouseX, mouseY, x, buttonWidth));
		drawButton(matrices, textRenderer, x + width - buttonWidth, y, buttonWidth, "+", value < max && active, isInside(mouseX, mouseY, x + width - buttonWidth, buttonWidth));

		// The value between the buttons
		DrawableHelper.fill(matrices, x + buttonWidth + 1, y, x + width - buttonWidth - 1, y + height, 0xFF000000);
		DrawableHelper.fill(matrices, x + buttonWidth + 2, y + 1, x + width - buttonWidth - 2, y + height - 1, 0xFF202020);
		final String text = formatValue(value);
		textRenderer.drawWithShadow(matrices, text, x + width / 2f - textRenderer.getWidth(text) / 2f, y + (height - 8) / 2f, 0xFFFFFF);
	}

	private boolean isInside(int mouseX, int mouseY, int left, int buttonWidth) {
		return mouseX >= left && mouseX < left + buttonWidth && mouseY >= getY() && mouseY < getY() + height;
	}

	private void drawButton(MatrixStack matrices, TextRenderer textRenderer, int left, int top, int buttonWidth, String label, boolean enabled, boolean hovered) {
		final int border = 0xFF000000;
		final int fill = !enabled ? 0xFF3A3A3A : hovered ? 0xFF7080C0 : 0xFF6C6C6C;
		DrawableHelper.fill(matrices, left, top, left + buttonWidth, top + height, border);
		DrawableHelper.fill(matrices, left + 1, top + 1, left + buttonWidth - 1, top + height - 1, fill);
		textRenderer.drawWithShadow(matrices, label, left + buttonWidth / 2f - textRenderer.getWidth(label) / 2f, top + (height - 8) / 2f, enabled ? 0xFFFFFF : 0xA0A0A0);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (!active || !visible || button != 0) {
			return false;
		}
		final int buttonWidth = buttonWidth();
		final boolean insideRow = mouseY >= getY() && mouseY < getY() + height;
		int direction = 0;
		if (insideRow && mouseX >= getX() && mouseX < getX() + buttonWidth) {
			direction = -1;
		} else if (insideRow && mouseX >= getX() + width - buttonWidth && mouseX < getX() + width) {
			direction = 1;
		}
		if (direction == 0) {
			return false;
		}
		playDownSound(MinecraftClient.getInstance().getSoundManager());
		change(direction);
		heldDirection = direction;
		heldSince = System.currentTimeMillis();
		lastRepeat = heldSince;
		return true;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		final boolean wasHeld = heldDirection != 0;
		heldDirection = 0;
		return wasHeld;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		return heldDirection != 0;
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder narration) {
	}

	private float snap(float v) {
		// The values made with the buttons are kept to two digits after the point
		return clamp(Math.round(v * 100F) / 100F);
	}

	private float clamp(float v) {
		return Math.max(min, Math.min(max, v));
	}

	private static String formatValue(float v) {
		final String text = String.format(java.util.Locale.ROOT, "%.4f", v);
		return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
	}
}
