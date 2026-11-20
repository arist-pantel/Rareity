package com.aristomenis.rareity.client.revenant;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Native 720p sheets: asynchronous PNG decoding, render-thread uploads, bounded memory. */
public final class RevenantClip {
    public static final int FPS = 60, FRAME_COUNT = 468;
    public static final int FRAME_WIDTH = 1280, FRAME_HEIGHT = 720;
    public static final int COLUMNS = 2, ROWS = 2, PADDING = 1;
    public static final int CELL_WIDTH = FRAME_WIDTH + 2 * PADDING;
    public static final int CELL_HEIGHT = FRAME_HEIGHT + 2 * PADDING;
    public static final int SHEET_WIDTH = COLUMNS * CELL_WIDTH;
    public static final int SHEET_HEIGHT = ROWS * CELL_HEIGHT;
    public static final int FRAMES_PER_PAGE = COLUMNS * ROWS;
    public static final int PAGE_COUNT = (FRAME_COUNT + FRAMES_PER_PAGE - 1) / FRAMES_PER_PAGE;
    public static final double SHOT_SECONDS = 7.65;
    public static final double DURATION_SECONDS = (double) FRAME_COUNT / FPS;
    private static final int DECODED_PAGE_LIMIT = 3;
    private static final double BUFFER_TIMEOUT_SECONDS = 10;
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Rareity-Revenant-PNG");
        thread.setDaemon(true);
        return thread;
    });
    private static final Set<Player> PLAYERS = new HashSet<>();
    private static boolean initialized;
    private static long serial;
    private static String lastError = "";

    private RevenantClip() {}

    private static Identifier pageId(int page) {
        return Identifier.fromNamespaceAndPath("rareity",
                String.format(Locale.ROOT, "textures/revenant/intro_hd/page_%03d.png", page));
    }

    /** Call once from RareityClient.onInitializeClient(). */
    public static void initialize() {
        if (initialized) return;
        initialized = true;
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath("rareity", "revenant_hd"),
                (ResourceManagerReloadListener) resources -> {
                    for (Player player : List.copyOf(PLAYERS)) {
                        player.aborted = true;
                        player.close();
                    }
                });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            for (Player player : List.copyOf(PLAYERS)) player.close();
            DECODER.shutdownNow();
        });
    }

    public static List<String> missingPages() {
        var resources = Minecraft.getInstance().getResourceManager();
        List<String> missing = new ArrayList<>();
        for (int page = 0; page < PAGE_COUNT; page++) {
            if (resources.getResource(pageId(page)).isEmpty()) missing.add(pageId(page).toString());
        }
        return missing;
    }

    public static String status() {
        return (PAGE_COUNT - missingPages().size()) + "/" + PAGE_COUNT
                + " HD sheets; native 1280x720, 60 fps; streaming"
                + (PLAYERS.isEmpty() ? "; idle" : "; decoded pages ready: "
                + PLAYERS.stream().mapToInt(p -> p.pages.readyCount()).sum())
                + (lastError.isEmpty() ? "" : "; last error: " + lastError);
    }

    /** Kept for existing preview/replay commands. Never loads all 117 textures. */
    public static void preload() {}

    public static Player begin() {
        Player player = new Player(Minecraft.getInstance().getResourceManager(), ++serial);
        PLAYERS.add(player);
        return player;
    }

    public static int frameAt(double seconds) {
        return Math.max(0, Math.min(FRAME_COUNT - 1, (int) Math.floor(seconds * FPS + 1e-7)));
    }

    public static final class Player implements AutoCloseable {
        private final long id;
        private final RevenantPageBuffer<NativeImage> pages;
        private Identifier currentTexture, previousTexture;
        private int currentPage = -1;
        private double seconds, stalled;
        private boolean closed, aborted, failed;

        private Player(ResourceManager resources, long id) {
            this.id = id;
            pages = new RevenantPageBuffer<>(DECODER, page -> {
                try (var input = resources.getResourceOrThrow(pageId(page)).open()) {
                    NativeImage image = NativeImage.read(input);
                    if (image.getWidth() != SHEET_WIDTH || image.getHeight() != SHEET_HEIGHT) {
                        image.close();
                        throw new IOException("Wrong HD sheet dimensions: " + pageId(page));
                    }
                    return image;
                }
            }, PAGE_COUNT, DECODED_PAGE_LIMIT);
        }

        public double seconds() { return seconds; }
        public boolean aborted() { return aborted; }
        public boolean failed() { return failed; }

        /** Playback waits for a missing sheet; the shot and smoke share this same clock. */
        public void advance(double delta) {
            if (closed) return;
            if (pages.failure() != null) { fail(pages.failure()); return; }
            // At most one page transition per GUI extraction. Older textures remain valid.
            double target = Math.min(DURATION_SECONDS,
                    Math.min(seconds + Math.max(0, delta),
                            (currentPage + 2) * (double) FRAMES_PER_PAGE / FPS - 1e-6));
            int wanted = frameAt(target) / FRAMES_PER_PAGE;
            if (wanted != currentPage) {
                NativeImage image = pages.take(wanted);
                if (image == null) {
                    stalled += Math.max(0, delta);
                    if (stalled > BUFFER_TIMEOUT_SECONDS) {
                        fail(new IOException("Timed out decoding " + pageId(wanted)));
                    } else if (currentPage >= 0) {
                        seconds = Math.min(target,
                                (currentPage + 1) * (double) FRAMES_PER_PAGE / FPS - 1e-6);
                    }
                    return;
                }
                var textures = Minecraft.getInstance().getTextureManager();
                DynamicTexture texture = null;
                try {
                    texture = new DynamicTexture(() -> "Rareity Revenant HD", image);
                    Identifier name = Identifier.fromNamespaceAndPath("rareity",
                            "dynamic/revenant_hd/" + id + "/" + wanted);
                    textures.register(name, texture);
                    // Release only a texture last drawn in an earlier extraction, never this one.
                    if (previousTexture != null) textures.release(previousTexture);
                    previousTexture = currentTexture;
                    currentTexture = name;
                    currentPage = wanted;
                } catch (RuntimeException error) {
                    if (texture != null) texture.close();
                    else image.close();
                    fail(error);
                    return;
                }
            }
            stalled = 0;
            seconds = target;
        }

        public void render(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
            if (closed || currentTexture == null) {
                if (!closed) {
                    graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xFF000000);
                    var font = Minecraft.getInstance().font;
                    String text = "Loading Revenant HD...";
                    graphics.text(font, text, (graphics.guiWidth() - font.width(text)) / 2,
                            graphics.guiHeight() / 2, 0xFFFFFFFF, false);
                }
                return;
            }
            int cell = frameAt(seconds) % FRAMES_PER_PAGE;
            graphics.blit(RenderPipelines.GUI_TEXTURED, currentTexture, x, y,
                    (float) ((cell % COLUMNS) * CELL_WIDTH + PADDING),
                    (float) ((cell / COLUMNS) * CELL_HEIGHT + PADDING),
                    width, height, FRAME_WIDTH, FRAME_HEIGHT, SHEET_WIDTH, SHEET_HEIGHT);
        }

        private void fail(Exception error) {
            failed = true;
            lastError = error.getMessage() == null ? error.toString() : error.getMessage();
            LoggerFactory.getLogger("rareity").error("Revenant HD playback failed", error);
            var client = Minecraft.getInstance();
            if (client.player != null) client.gui.hud.getChat().addClientSystemMessage(
                    Component.literal("[Rareity] HD video unavailable; showing the reward. "
                            + "Use /rareity revenant status and check latest.log."));
            close();
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            pages.close();
            var textures = Minecraft.getInstance().getTextureManager();
            if (currentTexture != null) textures.release(currentTexture);
            if (previousTexture != null) textures.release(previousTexture);
            currentTexture = previousTexture = null;
            PLAYERS.remove(this);
        }
    }
}
