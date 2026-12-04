package com.aristomenis.rareity.client.animation;

import com.aristomenis.rareity.client.settings.AnimationEvent;
import com.aristomenis.rareity.client.settings.AnimationSettings.Playback;

import com.aristomenis.rareity.client.revenant.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class RevenantAnimation implements DropAnimation {
    private Playback playback;

    @Override
    public AnimationEvent event() { return AnimationEvent.REVENANT; }

    private static final double SMOKE_SECONDS = 3.0;
    private static final int SMOKE_COUNT = 180;
    private static final float SHOT_VOLUME = 0.65F;
    private static final double SHOT_AT = RevenantClip.SHOT_SECONDS;
    private double endAt() { return SHOT_AT + SMOKE_SECONDS + playback.holdOnTimeline(); }

    private final RevenantDrop drop;
    private long lastFrameNanos;
    private double elapsed;
    private RevenantClip.Player clip;
    private boolean shotPlayed;

    public RevenantAnimation() { this(RevenantDrop.HEART); }

    public RevenantAnimation(RevenantDrop drop) {
        this.drop = java.util.Objects.requireNonNull(drop);
    }

    @Override public void start(Playback playback) {
        this.playback = playback;
        RevenantRewards.warm(drop);
        stop();
        clip = RevenantClip.begin();
        lastFrameNanos = System.nanoTime();
        elapsed = 0;
        shotPlayed = false;
    }

    @Override public void stop() {
        if (clip != null) clip.close();
    }

    @Override public boolean isFinished() {
        return elapsed >= endAt() || (clip != null && clip.aborted());
    }

    @Override public void render(GuiGraphicsExtractor graphics) {
        if (clip == null || isFinished()) return;
        long now = System.nanoTime();
        double delta = Math.min(0.1, Math.max(0, (now - lastFrameNanos) / 1_000_000_000.0));
        lastFrameNanos = now;
        if (elapsed < RevenantClip.DURATION_SECONDS) {
            clip.advance(delta * playback.speed());
            if (clip.failed()) {
                // A broken clip must not swallow a real reward.
                elapsed = Math.max(elapsed + delta * playback.speed(), SHOT_AT + 0.55);
                shotPlayed = true;
            } else {
                elapsed = clip.seconds();
            }
        } else {
            elapsed += delta * playback.speed();
        }
        if (elapsed >= endAt()) return;

        // Cover the full screen, preserving aspect ratio (crop edges on other ratios).
        double videoScale = Math.max(graphics.guiWidth() / (double) RevenantClip.FRAME_WIDTH,
                graphics.guiHeight() / (double) RevenantClip.FRAME_HEIGHT);
        int width = Math.max(1, (int) Math.ceil(RevenantClip.FRAME_WIDTH * videoScale));
        int height = Math.max(1, (int) Math.ceil(RevenantClip.FRAME_HEIGHT * videoScale));
        int x = (graphics.guiWidth() - width) / 2;
        int y = (graphics.guiHeight() - height) / 2;
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        double smokeAge = elapsed - SHOT_AT;

        if (smokeAge < 0.55) {
            clip.render(graphics, x, y, width, height);
        } else {
            clip.close();
        }

        if (!shotPlayed && smokeAge >= 0) {
            shotPlayed = true;
            if (smokeAge < 0.5 && playback.volume() > 0) {
                var sound = SoundEvent.createVariableRangeEvent(
                        Identifier.fromNamespaceAndPath("rareity", "revenant_shot"));
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(sound, 1.0F, SHOT_VOLUME * playback.volume()));
            }
        }

        if (smokeAge >= 0.75) {
            double enter = smooth((smokeAge - 0.75) / 0.7);
            double fade = 1 - smooth((elapsed - endAt() + 0.4) / 0.4);
            int alpha = (int) (255 * enter * fade);
            float iconScale = (float) (3.0 * enter * fade);
            RevenantRewards.render(graphics, drop, centerX, centerY, iconScale);
            text(graphics, "RARE DROP!", centerX, centerY - 43,
                    (alpha << 24) | 0xFFAA00);
            text(graphics, drop.displayName, centerX, centerY + 30,
                    (alpha << 24) | drop.color);
        }

        if (smokeAge >= 0) {
            RevenantSmoke.render(graphics, smokeAge, SMOKE_SECONDS, SMOKE_COUNT,
                    centerX, centerY - graphics.guiHeight() / 6);
        }
    }

    private static void text(GuiGraphicsExtractor graphics, String text,
                             int centerX, int y, int color) {
        if ((color >>> 24) < 4) return;
        var font = Minecraft.getInstance().font;
        graphics.text(font, text, centerX - font.width(text) / 2, y, color, true);
    }

    private static double smooth(double value) {
        double p = Math.max(0, Math.min(1, value));
        return p * p * (3 - 2 * p);
    }
}