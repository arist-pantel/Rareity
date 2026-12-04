package com.aristomenis.rareity.client.animation;

import com.aristomenis.rareity.client.settings.AnimationEvent;
import com.aristomenis.rareity.client.settings.AnimationSettings.Playback;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public interface DropAnimation {

    AnimationEvent event();

    void start(Playback playback);

    void render(GuiGraphicsExtractor graphics);

    boolean isFinished();

    default void stop() {}
}