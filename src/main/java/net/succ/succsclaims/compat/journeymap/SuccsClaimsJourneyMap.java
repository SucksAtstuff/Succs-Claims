package net.succ.succsclaims.compat.journeymap;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.event.FullscreenDisplayEvent;
import journeymap.api.v2.client.event.FullscreenMapEvent;
import journeymap.api.v2.client.event.FullscreenRenderEvent;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.client.event.PopupMenuEvent;
import journeymap.api.v2.client.fullscreen.IThemeButton;
import journeymap.api.v2.client.fullscreen.ModPopupMenu;
import journeymap.api.v2.client.fullscreen.ThemeButtonDisplay;
import journeymap.api.v2.client.model.MapPolygonWithHoles;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.model.TextProperties;
import journeymap.api.v2.client.util.PolygonHelper;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import journeymap.api.v2.common.event.impl.JourneyMapEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.succ.succsclaims.SuccsClaims;
import net.succ.succsclaims.claim.ClaimActions.Action;
import net.succ.succsclaims.client.ClientClaims;
import net.succ.succsclaims.client.ClientSetup;
import net.succ.succsclaims.network.ClaimActionPayload;
import net.succ.succsclaims.network.TeamDataPayload;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JourneyMap integration:
 * <ul>
 *   <li>draws claims on the fullscreen map and minimap,</li>
 *   <li>claim mode: a toolbar toggle on the fullscreen map. While it's on, left click/drag claims,
 *       right click/drag unclaims, and holding Shift makes those forceload / stop forceloading.
 *       Chunks are collected while the button is held and sent when it's released,</li>
 *   <li>a "Claims" submenu in the fullscreen right-click menu, and a button for the team screen.</li>
 * </ul>
 * JourneyMap finds this class by its annotation and nothing else references it, so the mod works
 * without JourneyMap installed.
 */
@JourneyMapPlugin(apiVersion = IClientAPI.API_VERSION)
public class SuccsClaimsJourneyMap implements IClientPlugin {
    /** Chunk outlines need a Y level; it doesn't matter for the normal top-down map. */
    private static final int POLYGON_Y = 64;
    private static final int LEFT_BUTTON = 0;
    private static final int RIGHT_BUTTON = 1;

    private IClientAPI api;

    // Claim mode
    private boolean claimMode;
    @Nullable
    private IThemeButton claimModeButton;
    /** What the current drag does: set from the mouse button and Shift when it starts. Null when not dragging. */
    @Nullable
    private Action mode;
    private int paintButton;
    private final Set<ChunkPos> selection = new LinkedHashSet<>();
    private boolean painting;
    @Nullable
    private ResourceKey<Level> paintDimension;
    @Nullable
    private ChunkPos lastPainted;

    @Nullable
    private ChunkPos hover;
    @Nullable
    private ResourceKey<Level> hoverDimension;
    private final List<PolygonOverlay> previewOverlays = new ArrayList<>();

    @Override
    public String getModId() {
        return SuccsClaims.MODID;
    }

    @Override
    public void initialize(IClientAPI api) {
        this.api = api;
        ClientClaims.addListener(() -> Minecraft.getInstance().execute(this::redraw));
        ClientEventRegistry.MAPPING_EVENT.subscribe(SuccsClaims.MODID, e -> Minecraft.getInstance().execute(() -> {
            if (e.getStage() == MappingEvent.Stage.MAPPING_STARTED) redraw();
            else api.removeAll(SuccsClaims.MODID);
        }));
        FullscreenEventRegistry.FULLSCREEN_POPUP_MENU_EVENT.subscribe(SuccsClaims.MODID, this::onPopupMenu);
        FullscreenEventRegistry.ADDON_BUTTON_DISPLAY_EVENT.subscribe(SuccsClaims.MODID, this::onAddonButtons);
        FullscreenEventRegistry.FULLSCREEN_MAP_CLICK_EVENT.subscribe(SuccsClaims.MODID, this::onClick);
        FullscreenEventRegistry.FULLSCREEN_MAP_DRAG_EVENT.subscribe(SuccsClaims.MODID, this::onDrag);
        FullscreenEventRegistry.FULLSCREEN_MAP_MOVE_EVENT.subscribe(SuccsClaims.MODID, this::onMove);
        FullscreenEventRegistry.FULLSCREEN_RENDER_EVENT.subscribe(SuccsClaims.MODID, this::onRender);
    }

    // ---------------------------------------------------------------- toolbar

    /** Fires each time the fullscreen map opens and builds its toolbar. */
    private void onAddonButtons(FullscreenDisplayEvent.AddonButtonDisplayEvent event) {
        if (!ClientClaims.isSynced()) return; // server doesn't have the mod
        cancelStroke();
        ThemeButtonDisplay display = event.getThemeButtonDisplay();
        claimModeButton = display.addThemeToggleButton("Claim mode", SuccsClaims.id("textures/journeymap/claim.png"),
                claimMode, b -> setClaimMode(!claimMode));
        claimModeButton.setTooltip("Claim mode",
                "Left click / drag: claim",
                "Right click / drag: unclaim",
                "Shift + left: forceload",
                "Shift + right: stop forceloading",
                "Click this button again to move the map normally.");
        IThemeButton team = display.addThemeButton("Team", SuccsClaims.id("textures/journeymap/team.png"),
                b -> ClientSetup.openTeamScreen());
        team.setTooltip("Team", "Manage your team, members, allies and protection settings.");
    }

    private void setClaimMode(boolean on) {
        claimMode = on;
        cancelStroke();
        if (claimModeButton != null) claimModeButton.setToggled(on);
        setHover(null, null);
    }

    // ---------------------------------------------------------------- claim mode painting

    private void onClick(FullscreenMapEvent.ClickEvent e) {
        int button = e.getButton();
        if (!claimMode || (button != LEFT_BUTTON && button != RIGHT_BUTTON)) return;
        cancel(e); // stop JourneyMap from dragging the map or opening its right-click menu
        if (e.getStage() != FullscreenMapEvent.Stage.PRE || painting) return;
        boolean shift = Screen.hasShiftDown();
        mode = button == LEFT_BUTTON ? (shift ? Action.FORCELOAD : Action.CLAIM) : (shift ? Action.UNFORCELOAD : Action.UNCLAIM);
        paintButton = button;
        selection.clear();
        painting = true;
        paintDimension = e.getLevel();
        lastPainted = null;
        paint(new ChunkPos(e.getLocation()));
    }

    private void onDrag(FullscreenMapEvent.MouseDraggedEvent e) {
        if (!claimMode || (e.getButton() != LEFT_BUTTON && e.getButton() != RIGHT_BUTTON)) return;
        cancel(e);
        if (painting && e.getButton() == paintButton && e.getStage() == FullscreenMapEvent.Stage.PRE
                && e.getLevel().equals(paintDimension)) {
            paint(new ChunkPos(e.getLocation()));
        }
    }

    /** JourneyMap sends move events from a worker thread, so hand them to the render thread. */
    private void onMove(FullscreenMapEvent.MouseMoveEvent e) {
        Minecraft.getInstance().execute(() -> handleMove(e));
    }

    private void handleMove(FullscreenMapEvent.MouseMoveEvent e) {
        checkMouseReleased();
        // JourneyMap only sends drag events for the left button, so right-button drags paint from move events
        if (painting && e.getInfo() != null && e.dimension != null && e.dimension.equals(paintDimension)) {
            paint(e.getInfo().getChunkPos());
        }
        if (!claimMode || e.getInfo() == null) {
            setHover(null, null);
            return;
        }
        setHover(e.getInfo().getChunkPos(), e.dimension);
    }

    /** JourneyMap has no mouse-release event, so check the button state every frame. */
    private void checkMouseReleased() {
        if (!painting) return;
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (GLFW.glfwGetMouseButton(window, paintButton) != GLFW.GLFW_PRESS) finishStroke();
    }

    /** Adds the chunk, and the chunks between it and the last one so fast drags don't leave gaps. */
    private void paint(ChunkPos pos) {
        ChunkPos from = lastPainted != null ? lastPainted : pos;
        int dx = pos.x - from.x, dz = pos.z - from.z;
        int steps = Math.max(Math.abs(dx), Math.abs(dz));
        boolean changed = false;
        for (int i = 0; i <= steps; i++) {
            ChunkPos p = steps == 0 ? pos : new ChunkPos(from.x + Math.round((float) dx * i / steps), from.z + Math.round((float) dz * i / steps));
            if (wouldChange(p) && selection.add(p)) changed = true;
        }
        lastPainted = pos;
        if (changed) showPreview();
    }

    /** Skip chunks the action can't change, so dragging over them doesn't spam "already done" counts. */
    private boolean wouldChange(ChunkPos pos) {
        if (mode == null) return false;
        ClientClaims.Claim claim = ClientClaims.at(paintDimension, pos);
        boolean mine = ClientClaims.isMine(claim);
        return switch (mode) {
            case CLAIM -> claim == null;
            case UNCLAIM -> mine;
            case FORCELOAD -> claim == null || (mine && !claim.forceLoaded());
            case UNFORCELOAD -> mine && claim.forceLoaded();
        };
    }

    private void finishStroke() {
        painting = false;
        if (mode != null && paintDimension != null && !selection.isEmpty()) {
            TeamDataPayload team = ClientClaims.team();
            int batch = team != null ? Math.max(1, team.maxChunksPerAction()) : 25;
            List<ChunkPos> all = new ArrayList<>(selection);
            for (int i = 0; i < all.size(); i += batch) {
                PacketDistributor.sendToServer(new ClaimActionPayload(mode, paintDimension,
                        List.copyOf(all.subList(i, Math.min(all.size(), i + batch)))));
            }
        }
        selection.clear();
        clearPreview();
        mode = null;
    }

    private void cancelStroke() {
        painting = false;
        mode = null;
        selection.clear();
        lastPainted = null;
        clearPreview();
    }

    /** Help strip at the bottom of the map while claim mode is on. */
    private void onRender(FullscreenRenderEvent e) {
        checkMouseReleased();
        if (!claimMode) return;
        GuiGraphics g = e.getGraphics();
        Font font = Minecraft.getInstance().font;
        String text = painting && mode != null
                ? switch (mode) {
                    case CLAIM -> "Claiming " + selection.size() + " chunk(s)... release to confirm";
                    case UNCLAIM -> "Unclaiming " + selection.size() + " chunk(s)... release to confirm";
                    case FORCELOAD -> "Forceloading " + selection.size() + " chunk(s)... release to confirm";
                    case UNFORCELOAD -> "Stopping forceload on " + selection.size() + " chunk(s)... release to confirm";
                }
                : "Claim mode   Left: claim   Right: unclaim   Shift+Left: forceload   Shift+Right: stop forceloading";
        int width = g.guiWidth();
        int w = font.width(text) + 16;
        int x = (width - w) / 2, y = g.guiHeight() - 46;
        g.fill(x, y, x + w, y + 16, 0xCC101114);
        g.fill(x, y, x + w, y + 1, 0xFF000000 | modeColor());
        g.drawString(font, text, x + 8, y + 4, 0xFFFFFFFF);
    }

    private static void cancel(JourneyMapEvent e) {
        if (e.isCancellable()) e.cancel();
    }

    // ---------------------------------------------------------------- right-click menu

    private void onPopupMenu(PopupMenuEvent.FullscreenPopupMenuEvent event) {
        if (claimMode) {
            cancel(event); // right click unclaims in claim mode
            return;
        }
        if (!ClientClaims.isSynced()) return;
        ResourceKey<Level> dim = event.getFullscreen().getUiState().dimension;
        ModPopupMenu menu = event.getPopupMenu().createSubItemList("Claims");
        menu.addMenuItem("Claim chunk", pos -> send(Action.CLAIM, dim, pos, 0));
        menu.addMenuItem("Claim 3x3 chunks", pos -> send(Action.CLAIM, dim, pos, 1));
        menu.addMenuItem("Claim 5x5 chunks", pos -> send(Action.CLAIM, dim, pos, 2));
        menu.addMenuItem("Unclaim chunk", pos -> send(Action.UNCLAIM, dim, pos, 0));
        menu.addMenuItem("Unclaim 3x3 chunks", pos -> send(Action.UNCLAIM, dim, pos, 1));
        menu.addMenuItem("Forceload chunk", pos -> send(Action.FORCELOAD, dim, pos, 0));
        menu.addMenuItem("Stop forceloading chunk", pos -> send(Action.UNFORCELOAD, dim, pos, 0));
        menu.addMenuItem("Team...", pos -> ClientSetup.openTeamScreen());
    }

    private static void send(Action action, ResourceKey<Level> dim, BlockPos pos, int radius) {
        PacketDistributor.sendToServer(ClaimActionPayload.square(action, dim, new ChunkPos(pos), radius));
    }

    // ---------------------------------------------------------------- overlays

    private void redraw() {
        if (api == null) return;
        api.removeAll(SuccsClaims.MODID);
        for (Map.Entry<ResourceKey<Level>, Map<Long, ClientClaims.Claim>> dim : ClientClaims.all().entrySet()) {
            // Group by team so each team's touching chunks become one outlined area
            Map<ClientClaims.TeamInfo, List<ChunkPos>> claimed = new HashMap<>();
            Map<ClientClaims.TeamInfo, List<ChunkPos>> forced = new HashMap<>();
            dim.getValue().forEach((pos, claim) -> {
                claimed.computeIfAbsent(claim.team(), t -> new ArrayList<>()).add(new ChunkPos(pos));
                if (claim.forceLoaded()) forced.computeIfAbsent(claim.team(), t -> new ArrayList<>()).add(new ChunkPos(pos));
            });
            claimed.forEach((team, chunks) -> showClaims(dim.getKey(), team, chunks, false));
            forced.forEach((team, chunks) -> showClaims(dim.getKey(), team, chunks, true));
        }
        // removeAll also took away the claim-mode overlays
        previewOverlays.clear();
        if (!selection.isEmpty()) showPreview();
        ChunkPos h = hover;
        hover = null;
        setHover(h, hoverDimension);
    }

    private void showClaims(ResourceKey<Level> dim, ClientClaims.TeamInfo team, List<ChunkPos> chunks, boolean forced) {
        ShapeProperties shape = forced
                // Drawn on top of the claim: a darker fill and a white outline
                ? new ShapeProperties().setFillColor(team.color()).setFillOpacity(0.3F)
                        .setStrokeColor(0xFFFFFF).setStrokeOpacity(0.9F).setStrokeWidth(1.5F)
                : new ShapeProperties().setFillColor(team.color()).setFillOpacity(0.25F)
                        .setStrokeColor(team.color()).setStrokeOpacity(0.9F).setStrokeWidth(2F);
        String title = forced ? team.name() + " (forceloaded)" : team.name();
        for (MapPolygonWithHoles polygon : PolygonHelper.createChunksPolygon(chunks, POLYGON_Y)) {
            PolygonOverlay overlay = new PolygonOverlay(SuccsClaims.MODID, dim, shape, polygon);
            overlay.setOverlayGroupName(forced ? "Forceloaded chunks" : "Claims")
                    .setTitle(title)
                    .setDisplayOrder(forced ? 101 : 100);
            if (!forced) {
                overlay.setLabel(team.name()).setTextProperties(new TextProperties()
                        .setActiveUIs(Context.UI.Fullscreen).setColor(team.color()).setOpacity(1F)
                        .setBackgroundOpacity(0.4F).setFontShadow(true));
            }
            show(overlay);
        }
    }

    /** The chunks selected so far in the current drag, in the mode's color. */
    private void showPreview() {
        clearPreview();
        ShapeProperties shape = new ShapeProperties().setFillColor(modeColor()).setFillOpacity(0.45F)
                .setStrokeColor(modeColor()).setStrokeOpacity(1F).setStrokeWidth(2F);
        for (MapPolygonWithHoles polygon : PolygonHelper.createChunksPolygon(selection, POLYGON_Y)) {
            PolygonOverlay overlay = new PolygonOverlay(SuccsClaims.MODID, paintDimension, shape, polygon);
            overlay.setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(200);
            previewOverlays.add(overlay);
            show(overlay);
        }
    }

    private void clearPreview() {
        if (api != null) previewOverlays.forEach(api::remove);
        previewOverlays.clear();
    }

    @Nullable
    private PolygonOverlay hoverOverlay;

    /** Outlines the chunk under the mouse while a claim mode is on. */
    private void setHover(@Nullable ChunkPos pos, @Nullable ResourceKey<Level> dim) {
        if (pos != null && pos.equals(hover) && dim != null && dim.equals(hoverDimension)) return;
        if (hoverOverlay != null && api != null) api.remove(hoverOverlay);
        hoverOverlay = null;
        hover = pos;
        hoverDimension = dim;
        if (pos == null || dim == null || !claimMode) return;
        ShapeProperties shape = new ShapeProperties().setFillColor(modeColor()).setFillOpacity(0.2F)
                .setStrokeColor(modeColor()).setStrokeOpacity(1F).setStrokeWidth(2F);
        hoverOverlay = new PolygonOverlay(SuccsClaims.MODID, dim, shape, PolygonHelper.createChunkPolygon(pos.x, POLYGON_Y, pos.z));
        hoverOverlay.setActiveUIs(Context.UI.Fullscreen).setDisplayOrder(201);
        show(hoverOverlay);
    }

    private int modeColor() {
        if (mode == null) return Screen.hasShiftDown() ? 0xFFFF55 : 0xFFFFFF; // hovering, not dragging
        return switch (mode) {
            case CLAIM -> 0x55FF55;
            case UNCLAIM -> 0xFF5555;
            case FORCELOAD -> 0xFFFF55;
            case UNFORCELOAD -> 0xFFAA00;
        };
    }

    private void show(PolygonOverlay overlay) {
        try {
            api.show(overlay);
        } catch (Exception e) {
            SuccsClaims.LOGGER.error("Couldn't show claim overlay on JourneyMap", e);
        }
    }
}
