package com.aristomenis.rareity.client.animation;

import com.aristomenis.rareity.client.settings.AnimationEvent;
import com.aristomenis.rareity.client.settings.AnimationSettings;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayDeque;
import java.util.Deque;

public final class AnimationManager {

    private record QueuedAnimation(DropAnimation animation, boolean replay) {}

    private final AnimationSettings settings;
    private DropAnimation active;

    private final Deque<QueuedAnimation> queue =
            new ArrayDeque<>();

    public AnimationManager(AnimationSettings settings) {
        this.settings = settings;
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> clear()
        );
    }

    public void play(DropAnimation animation) {
        clear();
        active = animation;
        active.start(settings.playback(active.event()));
    }

    public void enqueue(DropAnimation animation) {
        if (settings.enabled(animation.event())) enqueue(animation, false);
    }

    public void enqueueReplay(DropAnimation animation) {
        enqueue(animation, true);
    }

    private void enqueue(DropAnimation animation, boolean replay) {
        if (queue.size() < 32) queue.addLast(new QueuedAnimation(animation, replay));
    }

    public void cancel(DropAnimation animation) {
        if (active == animation) {
            active.stop();
            active = null;
        }
        if (queue.removeIf(entry -> entry.animation() == animation)) animation.stop();
    }

    public boolean contains(DropAnimation animation) {
        return active == animation || queue.stream().anyMatch(entry -> entry.animation() == animation);
    }

    private void clear() {
        if (active != null) active.stop();
        active = null;
        for (QueuedAnimation entry : queue) entry.animation().stop();
        queue.clear();
    }

    public void render(
            GuiGraphicsExtractor graphics,
            DeltaTracker tracker
    ) {
        var client = Minecraft.getInstance();

        if (client.player == null || client.level == null) {
            clear();
            return;
        }

        if (active != null && active.isFinished()) {
            active.stop();
            active = null;
        }

        while (active == null && !queue.isEmpty()) {
            QueuedAnimation entry = queue.removeFirst();
            if (entry.replay() || settings.enabled(entry.animation().event())) {
                active = entry.animation();
                active.start(settings.playback(active.event()));
            } else {
                entry.animation().stop();
            }
        }

        if (active == null) return;
        if (active.event().fullScreen()) {
            active.render(graphics);
            return;
        }

        float x = graphics.guiWidth() / 2;
        float y = graphics.guiHeight() - 115;
        if (active.event() == AnimationEvent.SCATHA
                || active.event() == AnimationEvent.GHOST) {
            y = Math.max(78, y);
        }
        float offsetX = (float) settings.number("hud.x", 0, -0.35, 0.35) * graphics.guiWidth();
        float offsetY = (float) settings.number("hud.y", 0, -0.35, 0.35) * graphics.guiHeight();
        float scale = (float) settings.number("hud.scale", 1, 0.5, 1.5);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x + offsetX, y + offsetY);
            graphics.pose().scale(scale, scale);
            graphics.pose().translate(-x, -y);
            active.render(graphics);
        } finally {
            graphics.pose().popMatrix();
        }
    }
}