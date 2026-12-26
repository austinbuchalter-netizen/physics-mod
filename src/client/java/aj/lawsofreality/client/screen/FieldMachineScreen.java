package aj.lawsofreality.client.screen;

import java.util.function.IntUnaryOperator;

import aj.lawsofreality.LawsOfReality;
import aj.lawsofreality.field.PhysicsField;
import aj.lawsofreality.menu.FieldMachineMenu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Shows a machine's settings and energy. It never changes anything itself; it asks the server through the menu. */
public class FieldMachineScreen extends AbstractContainerScreen<FieldMachineMenu> {
	private static final Identifier TEXTURE = LawsOfReality.id("textures/gui/field_machine.png");
	private static final int TEXTURE_SIZE = 256;
	private static final int WIDTH = 176;
	private static final int HEIGHT = 200;
	private static final int CONTROL_WIDTH = 160;
	private static final int CONTROL_HEIGHT = 18;
	private static final int BAR_X = 31;
	private static final int BAR_Y = 84;
	private static final int BAR_WIDTH = 82;
	private static final int BAR_HEIGHT = 6;
	private static final int TEXT_COLOR = 0xFF404040;
	private static final int BAR_COLOR = 0xFF34B8B0;

	private Button lawButton;
	private Button toggleButton;
	private SettingSlider radiusSlider;
	private SettingSlider intensitySlider;

	public FieldMachineScreen(FieldMachineMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
		inventoryLabelY = FieldMachineMenu.INVENTORY_Y - 11;
	}

	@Override
	protected void init() {
		super.init();
		int x = leftPos + 8;
		lawButton = addRenderableWidget(Button.builder(Component.empty(), _ -> press(FieldMachineMenu.lawButton(menu.nextLaw())))
				.bounds(x, topPos + 18, CONTROL_WIDTH, CONTROL_HEIGHT).build());
		radiusSlider = addRenderableWidget(new SettingSlider(x, topPos + 39, "radius", FieldMachineMenu.DATA_RADIUS,
				PhysicsField.MIN_RADIUS, PhysicsField.MAX_RADIUS, FieldMachineMenu::radiusButton));
		intensitySlider = addRenderableWidget(new SettingSlider(x, topPos + 60, "intensity", FieldMachineMenu.DATA_INTENSITY,
				PhysicsField.MIN_INTENSITY, PhysicsField.MAX_INTENSITY, FieldMachineMenu::intensityButton));
		toggleButton = addRenderableWidget(Button.builder(Component.empty(), _ -> press(FieldMachineMenu.toggleButton()))
				.bounds(leftPos + 118, topPos + 83, 50, CONTROL_HEIGHT).build());
		showServerValues();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		showServerValues();
	}

	private void showServerValues() {
		lawButton.setMessage(Component.translatable("gui.laws-of-reality.law", menu.law().displayName()));
		toggleButton.setMessage(Component.translatable(isEnabled() ? "gui.laws-of-reality.turn_off" : "gui.laws-of-reality.turn_on"));
		radiusSlider.showServerValue();
		intensitySlider.showServerValue();
	}

	private void press(int button) {
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
	}

	private boolean isEnabled() {
		return menu.value(FieldMachineMenu.DATA_ENABLED) != 0;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, TEXTURE_SIZE, TEXTURE_SIZE);
		int filled = BAR_WIDTH * menu.value(FieldMachineMenu.DATA_CHARGE) / FieldMachineMenu.FULL_CHARGE;
		graphics.fill(leftPos + BAR_X, topPos + BAR_Y, leftPos + BAR_X + filled, topPos + BAR_Y + BAR_HEIGHT, BAR_COLOR);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		super.extractLabels(graphics);
		graphics.text(font, status(), BAR_X - 1, BAR_Y + BAR_HEIGHT + 3, TEXT_COLOR, false);
	}

	private Component status() {
		int seconds = menu.value(FieldMachineMenu.DATA_SECONDS_LEFT);

		if (seconds == 0) {
			return Component.translatable("gui.laws-of-reality.needs_fuel");
		}

		String time = seconds >= 3600
				? "%d:%02d:%02d".formatted(seconds / 3600, seconds / 60 % 60, seconds % 60)
				: "%d:%02d".formatted(seconds / 60, seconds % 60);
		boolean running = menu.value(FieldMachineMenu.DATA_ACTIVE) != 0;
		return Component.translatable(running ? "gui.laws-of-reality.running" : "gui.laws-of-reality.ready", time);
	}

	/** A slider over whole numbers that follows the server, except while the player is moving it. */
	private final class SettingSlider extends AbstractSliderButton {
		/** How long to keep showing the player's choice while waiting for the server to confirm it. */
		private static final int CONFIRM_TICKS = 20;

		private final String name;
		private final int dataIndex;
		private final int min;
		private final int max;
		private final IntUnaryOperator button;
		private int shown;
		private int waiting;
		private boolean dragging;

		private SettingSlider(int x, int y, String name, int dataIndex, int min, int max, IntUnaryOperator button) {
			super(x, y, CONTROL_WIDTH, CONTROL_HEIGHT, Component.empty(), 0.0);
			this.name = name;
			this.dataIndex = dataIndex;
			this.min = min;
			this.max = max;
			this.button = button;
			show(menu.value(dataIndex));
		}

		private void showServerValue() {
			int onServer = menu.value(dataIndex);

			if (onServer == shown) {
				waiting = 0;
			} else if (!dragging && --waiting <= 0) {
				show(onServer);
			}
		}

		private void show(int setting) {
			shown = setting;
			value = Math.clamp((double) (setting - min) / (max - min), 0.0, 1.0);
			updateMessage();
		}

		@Override
		public void onClick(MouseButtonEvent event, boolean doubleClick) {
			dragging = true;
			super.onClick(event, doubleClick);
		}

		@Override
		public void onRelease(MouseButtonEvent event) {
			dragging = false;
			super.onRelease(event);
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable("gui.laws-of-reality." + name, shown));
		}

		@Override
		protected void applyValue() {
			int setting = min + (int) Math.round(value * (max - min));

			if (setting != shown) {
				shown = setting;
				waiting = CONFIRM_TICKS;
				press(button.applyAsInt(setting));
			}
		}
	}
}
