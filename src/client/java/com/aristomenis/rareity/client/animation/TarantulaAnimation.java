package com.aristomenis.rareity.client.animation;

import com.aristomenis.rareity.client.settings.AnimationEvent;
import com.aristomenis.rareity.client.settings.AnimationSettings.Playback;

import com.aristomenis.rareity.client.tarantula.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

public final class TarantulaAnimation implements DropAnimation {
    private Playback playback;

    @Override
    public AnimationEvent event() { return AnimationEvent.TARANTULA; }

    private static final double SMOKE_SECONDS = 3.0;
    private static final int SMOKE_COUNT = 180;
    private static final float IMPACT_VOLUME = 0.45F;
    private static final double[] IMPACTS = {2.65, 4.70, 6.95};
    private static final double REVEAL_AT = TarantulaClip.REVEAL_SECONDS;
    private double endAt() { return REVEAL_AT + SMOKE_SECONDS + playback.holdOnTimeline(); }

    private final TarantulaDrop drop;
    private long lastFrameNanos;
    private double elapsed;
    private TarantulaClip.Player clip;
    private int playedImpacts;
    private final int quantity;

    public TarantulaAnimation() { this(TarantulaDrop.PRIMORDIAL_EYE); }

    public TarantulaAnimation(TarantulaDrop drop) { this(drop, 1); }

    public TarantulaAnimation(TarantulaDrop drop, int quantity) {
        this.drop = java.util.Objects.requireNonNull(drop);
        if (quantity < 1) throw new IllegalArgumentException("Invalid quantity");
        this.quantity = quantity;
    }

    @Override public void start(Playback playback) {
        this.playback = playback;
        TarantulaRewards.warm(drop);
        stop();
        clip = TarantulaClip.begin();
        lastFrameNanos = System.nanoTime();
        elapsed = 0;
        playedImpacts = 0;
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
        if (elapsed < TarantulaClip.DURATION_SECONDS) {
            clip.advance(delta * playback.speed());
            if (clip.failed()) {
                // A broken clip must not swallow a real reward.
                elapsed = Math.max(elapsed + delta * playback.speed(), REVEAL_AT + 0.55);
                playedImpacts = IMPACTS.length;
            } else {
                elapsed = clip.seconds();
            }
        } else {
            elapsed += delta * playback.speed();
        }
        if (elapsed >= endAt()) return;

        // Cover the full screen, preserving aspect ratio (crop edges on other ratios).
        double videoScale = Math.max(graphics.guiWidth() / (double) TarantulaClip.FRAME_WIDTH,
                graphics.guiHeight() / (double) TarantulaClip.FRAME_HEIGHT);
        int width = Math.max(1, (int) Math.ceil(TarantulaClip.FRAME_WIDTH * videoScale));
        int height = Math.max(1, (int) Math.ceil(TarantulaClip.FRAME_HEIGHT * videoScale));
        int x = (graphics.guiWidth() - width) / 2;
        int y = (graphics.guiHeight() - height) / 2;
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        double smokeAge = elapsed - REVEAL_AT;

        if (smokeAge < 0.55) {
            clip.render(graphics, x, y, width, height);
        } else {
            clip.close();
        }

        while (playedImpacts < IMPACTS.length && elapsed >= IMPACTS[playedImpacts]) {
            int impact = playedImpacts++;
            if (elapsed - IMPACTS[impact] < 0.25 && playback.volume() > 0) {
                var event = impact == 2
                        ? net.minecraft.sounds.SoundEvents.TURTLE_EGG_BREAK
                        : net.minecraft.sounds.SoundEvents.TURTLE_EGG_CRACK;
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(event, 1.0F, IMPACT_VOLUME * playback.volume()));
            }
        }

        if (smokeAge >= 0.75) {
            double enter = smooth((smokeAge - 0.75) / 0.7);
            double fade = 1 - smooth((elapsed - endAt() + 0.4) / 0.4);
            int alpha = (int) (255 * enter * fade);
            float iconScale = (float) (3.0 * enter * fade);
            TarantulaRewards.render(graphics, drop, centerX, centerY, iconScale);
            text(graphics, "RARE DROP!", centerX, centerY - 43,
                    (alpha << 24) | 0xFFAA00);
            text(graphics, drop.displayName + (quantity > 1 ? " x" + quantity : ""), centerX, centerY + 30,
                    (alpha << 24) | drop.color);
        }

        if (smokeAge >= 0) {
            TarantulaSmoke.render(graphics, smokeAge, SMOKE_SECONDS, SMOKE_COUNT,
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