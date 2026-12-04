package com.aristomenis.rareity.client.settings;

import com.aristomenis.rareity.client.animation.*;
import com.aristomenis.rareity.client.ghost.GhostDrop;
import com.aristomenis.rareity.client.revenant.RevenantDrop;
import com.aristomenis.rareity.client.tarantula.TarantulaDrop;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Locale;

public final class SettingsScreen extends Screen {
    private static final int AMBER = 0xFFFFC36A;
    private static final int TEXT = 0xFFF0ECE4;
    private static final int MUTED = 0xFFA5A7B3;
    private static final int EDGE = 0xFF515362;
    private static final int PANEL = 0xF4191A21;
    private static final int ROW = 0xFF262831;
    private static final int PANEL_HEIGHT = 210;
    private static final int CONTROL_HEIGHT = 19;

    private final AnimationManager manager;
    private final AnimationSettings settings;
    private final EnumMap<AnimationEvent, ItemStack> icons = new EnumMap<>(AnimationEvent.class);
    private final ItemStack web = new ItemStack(Items.COBWEB);
    private AnimationEvent selected = AnimationEvent.TARANTULA;
    private boolean general;
    private boolean editingHud;
    private boolean draggingHud;
    private int left;
    private int top;
    private int panelWidth;
    private int eventWidth;
    private int detailX;
    private int detailWidth;
    private boolean saveFailed;

    public SettingsScreen(AnimationManager manager, AnimationSettings settings) {
        super(Component.literal("Rareity Settings"));
        this.manager = manager;
        this.settings = settings;
        icons.put(AnimationEvent.FISHING, new ItemStack(Items.FISHING_ROD));
        icons.put(AnimationEvent.CORPSE, new ItemStack(Items.PACKED_ICE));
        icons.put(AnimationEvent.SCATHA, new ItemStack(Items.STRING));
        icons.put(AnimationEvent.GHOST, new ItemStack(Items.ECHO_SHARD));
        icons.put(AnimationEvent.REVENANT, new ItemStack(Items.SKELETON_SKULL));
        icons.put(AnimationEvent.TARANTULA, new ItemStack(Items.TURTLE_EGG));
    }

    public static void registerKey(AnimationManager manager, AnimationSettings settings) {
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("rareity", "settings"));
        var key = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.rareity.settings", GLFW.GLFW_KEY_UNKNOWN, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) {
                if (client.gui.screen() == null && client.level != null) {
                    client.gui.setScreen(new SettingsScreen(manager, settings));
                }
            }
        });
    }

    @Override
    protected void init() {
        panelWidth = Math.min(440, width - 12);
        left = (width - panelWidth) / 2;
        top = Math.max(2, (height - PANEL_HEIGHT) / 2);
        eventWidth = Math.max(142, (panelWidth - 22) / 2);
        detailX = left + eventWidth + 14;
        detailWidth = panelWidth - eventWidth - 22;
        if (editingHud) {
            hudEditor();
            return;
        }
        toggle("Rareity", "enabled", left + panelWidth - 80, top + 5, 72);
        eventList();
        if (general) generalControls();
        else eventControls();
        footer();
    }

    private void eventList() {
        int x = left + 8;
        int y = top + 46;
        for (AnimationEvent event : AnimationEvent.values()) {
            var row = new SettingsButton(event.label, x, y, eventWidth - 34, () -> {
                selected = event;
                general = false;
                rebuild();
            }) {
                @Override
                protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                    boolean selectedRow = !general && selected == event;
                    controlSurface(graphics, this, selectedRow);
                    graphics.item(icons.get(event), getX() + 3, getY() + 1);
                    int textX = getX() + 21;
                    graphics.text(font, font.plainSubstrByWidth(event.label, getWidth() - 24),
                            textX, getY() + 5, TEXT, false);
                }
            };
            addRenderableWidget(row);
            toggle("", AnimationSettings.key(event, "enabled"), x + eventWidth - 31, y, 31);
            y += 22;
        }
    }

    private void eventControls() {
        int y = top + 46;
        slider("Playback speed", AnimationSettings.key(selected, "speed"), 1, 0.5, 2, 0.05,
                "%.2fx", detailX, y, detailWidth);
        slider("Reward hold", AnimationSettings.key(selected, "hold"), selected.defaultHold, 1.5, 10, 0.05,
                "%.2f s", detailX, y + 21, detailWidth);
        if (selected.fullScreen()) {
            slider("Event volume", AnimationSettings.key(selected, "volume"), 1, 0, 1, 0.05,
                    "%.0f%%", detailX, y + 42, detailWidth - 30);
            toggle("", AnimationSettings.key(selected, "sound"), detailX + detailWidth - 27, y + 42, 27);
        }
        button("Preview", detailX, top + 158, detailWidth, () -> preview(selected));
    }

    private void generalControls() {
        int y = top + 46;
        toggle("Rareity sounds", "sound", detailX, y, detailWidth);
        slider("Master volume", "volume", 1, 0, 1, 0.05, "%.0f%%", detailX, y + 22, detailWidth);
        button("Edit HUD layout", detailX, y + 44, detailWidth, () -> {
            editingHud = true;
            rebuild();
        });
    }

    private void footer() {
        int buttonWidth = (panelWidth - 24) / 3;
        int y = top + PANEL_HEIGHT - 24;
        button("HUD & Sound", left + 8, y, buttonWidth, () -> {
            general = true;
            rebuild();
        });
        button("Reset defaults", left + 12 + buttonWidth, y, buttonWidth, () -> {
            settings.reset();
            saveFailed = !settings.save();
            rebuild();
        });
        button("Done", left + panelWidth - buttonWidth - 8, y, buttonWidth, this::onClose);
    }

    private void hudEditor() {
        slider("HUD scale", "hud.scale", 1, 0.5, 1.5, 0.05, "%.2fx", left, height - 45, panelWidth);
        button("Back", left, height - 22, panelWidth / 2 - 2, () -> {
            editingHud = false;
            draggingHud = false;
            rebuild();
        });
        button("Preview HUD", left + panelWidth / 2 + 2, height - 22, panelWidth / 2 - 2,
                () -> preview(AnimationEvent.FISHING));
    }

    private double hudX() {
        return width / 2 + width * settings.number("hud.x", 0, -0.35, 0.35);
    }

    private double hudY() {
        return height - 115 + height * settings.number("hud.y", 0, -0.35, 0.35);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double scale = settings.number("hud.scale", 1, 0.5, 1.5);
        if (editingHud && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && Math.abs(event.x() - hudX()) <= 64 * scale
                && Math.abs(event.y() - hudY()) <= 14 * scale) {
            draggingHud = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingHud) return super.mouseDragged(event, dx, dy);
        settings.setNumber("hud.x", Math.clamp((hudX() + dx - width / 2) / width, -0.35, 0.35));
        double y = Math.clamp(hudY() + dy, 35, height - 65);
        settings.setNumber("hud.y", Math.clamp((y - (height - 115)) / height, -0.35, 0.35));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!draggingHud) return super.mouseReleased(event);
        draggingHud = false;
        return true;
    }

    private void preview(AnimationEvent event) {
        DropAnimation animation = switch (event) {
            case FISHING -> new FishingFestivalAnimation();
            case CORPSE -> new CorpseAnimation();
            case SCATHA -> new ScathaAnimation();
            case GHOST -> new GhostAnimation(GhostDrop.PLASMA, 1);
            case REVENANT -> new RevenantAnimation(RevenantDrop.HEART);
            case TARANTULA -> new TarantulaAnimation(TarantulaDrop.PRIMORDIAL_EYE);
        };
        if (minecraft.level == null || minecraft.player == null) return;
        if (saveAndClose()) manager.play(animation);
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void toggle(String label, String key, int x, int y, int width) {
        String description = label.isEmpty() ? toggleDescription(key) : label;
        String state = settings.toggle(key) ? "ON" : "OFF";
        addRenderableWidget(new SettingsButton(description + " " + state, x, y, width, () -> {
            settings.setToggle(key, !settings.toggle(key));
            saveFailed = !settings.save();
            rebuild();
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                controlSurface(graphics, this, false);
                String caption = label.isEmpty() ? state : label + " " + state;
                graphics.centeredText(font, caption, getX() + getWidth() / 2, getY() + 5,
                        settings.toggle(key) ? AMBER : MUTED);
            }
        });
    }

    private String toggleDescription(String key) {
        for (AnimationEvent event : AnimationEvent.values()) {
            if (key.equals(AnimationSettings.key(event, "enabled"))) return event.label;
        }
        return selected.label + " sound";
    }

    private void button(String label, int x, int y, int width, Runnable action) {
        addRenderableWidget(new SettingsButton(label, x, y, width, action));
    }

    private class SettingsButton extends Button {
        SettingsButton(String label, int x, int y, int width, Runnable action) {
            super(x, y, width, CONTROL_HEIGHT, Component.literal(label), ignored -> action.run(), DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            controlSurface(graphics, this, false);
            graphics.centeredText(font, getMessage(), getX() + getWidth() / 2, getY() + 5, TEXT);
        }
    }

    private void controlSurface(GuiGraphicsExtractor graphics, SettingsButton control, boolean selected) {
        int x = control.getX();
        int y = control.getY();
        int right = x + control.getWidth();
        int bottom = y + control.getHeight();
        graphics.fill(x, y, right, bottom, selected || control.isFocused() ? AMBER : EDGE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, control.isHovered() ? 0xFF3A3B49 : ROW);
    }

    private void slider(String label, String key, double fallback, double min, double max,
                        double step, String format, int x, int y, int width) {
        double initial = settings.number(key, fallback, min, max);
        addRenderableWidget(new AbstractSliderButton(x, y, width, CONTROL_HEIGHT,
                Component.literal(label + " " + sliderValue(format, initial)), (initial - min) / (max - min)) {
            private double amount() {
                return Math.clamp(Math.round((min + value * (max - min)) / step) * step, min, max);
            }

            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                int left = getX();
                int top = getY();
                int right = left + getWidth();
                String display = sliderValue(format, amount());
                int valueX = right - font.width(display) - 2;
                String caption = font.plainSubstrByWidth(label, Math.max(0, valueX - left - 5));
                graphics.text(font, caption, left + 1, top, TEXT, false);
                graphics.text(font, display, valueX, top, TEXT, false);
                int handle = left + 4 + (int) Math.round(value * (getWidth() - 8));
                graphics.fill(left, top + 12, right, top + 16, EDGE);
                graphics.fill(left, top + 12, handle, top + 16, AMBER);
                graphics.fill(handle - 2, top + 10, handle + 3, top + 18,
                        isHoveredOrFocused() ? AMBER : TEXT);
            }

            @Override
            protected void updateMessage() {
                setMessage(Component.literal(label + " " + sliderValue(format, amount())));
            }

            @Override
            protected void applyValue() {
                settings.setNumber(key, amount());
            }
        });
    }

    private static String sliderValue(String format, double number) {
        double display = format.endsWith("%%") ? number * 100 : number;
        return String.format(Locale.ROOT, format, display);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (editingHud) {
            int x = (int) Math.round(hudX());
            int y = (int) Math.round(hudY());
            double scale = settings.number("hud.scale", 1, 0.5, 1.5);
            int halfWidth = (int) Math.round(64 * scale);
            int halfHeight = (int) Math.round(14 * scale);
            graphics.fill(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, 0xE6293548);
            graphics.centeredText(font, "Drag to move", x, y - font.lineHeight / 2, 0xFFFFCC66);
            graphics.centeredText(font, "Overlay position", width / 2, 8, 0xFFFFCC66);
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            return;
        }
        drawPanel(graphics);
        graphics.nextStratum();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (saveFailed) {
            graphics.centeredText(font, "Settings could not be saved. Check the game log.",
                    width / 2, Math.min(height - 9, top + PANEL_HEIGHT + 2), 0xFFFF7777);
        }
    }

    private void drawPanel(GuiGraphicsExtractor graphics) {
        int right = left + panelWidth;
        int bottom = top + PANEL_HEIGHT;
        graphics.fill(left + 3, top - 1, right - 3, bottom + 1, EDGE);
        graphics.fill(left - 1, top + 3, right + 1, bottom - 3, EDGE);
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left + 1, top + 29, right - 1, top + 30, EDGE);
        graphics.fill(left + 1, bottom - 29, right - 1, bottom - 28, EDGE);
        graphics.fill(detailX - 4, top + 31, detailX - 3, bottom - 30, EDGE);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(left + 8, top + 8);
            graphics.pose().scale(1.4f, 1.4f);
            graphics.text(font, "Rareity Settings", 0, 0, TEXT, true);
        } finally {
            graphics.pose().popMatrix();
        }
        section(graphics, "Animations", left + 8, top + 33, eventWidth);
        section(graphics, general ? "HUD & Sound" : selected.label, detailX, top + 33, detailWidth);
        if (!general) drawPreviewTile(graphics);
    }

    private void section(GuiGraphicsExtractor graphics, String title, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 11, ROW);
        graphics.fill(x, y, x + 2, y + 11, AMBER);
        graphics.text(font, title, x + 5, y + 1, TEXT, false);
    }

    private void drawPreviewTile(GuiGraphicsExtractor graphics) {
        int x = detailX;
        int y = top + (selected.fullScreen() ? 109 : 89);
        int right = x + detailWidth;
        int bottom = top + 155;
        int center = (x + right) / 2;
        graphics.fill(x, y, right, bottom, EDGE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFF181923);
        graphics.fill(x + 1, bottom - 12, right - 1, bottom - 1, 0xFF30313D);
        graphics.fill(x + 1, bottom - 12, right - 1, bottom - 11, 0xFF434555);
        graphics.fill(center - 17, bottom - 8, center + 17, bottom - 4, 0xFF181920);
        if (selected == AnimationEvent.TARANTULA) {
            graphics.item(web, x + 5, y + 10);
            graphics.item(web, right - 21, y + 5);
        }
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(center - 16, bottom - 39);
            graphics.pose().scale(2f, 2f);
            graphics.item(icons.get(selected), 0, 0);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        saveAndClose();
    }

    private boolean saveAndClose() {
        saveFailed = !settings.save();
        if (saveFailed) return false;
        super.onClose();
        return true;
    }

    @Override
    public void removed() {
        settings.save();
        super.removed();
    }
}
