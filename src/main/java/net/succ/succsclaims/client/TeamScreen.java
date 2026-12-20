package net.succ.succsclaims.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.succ.succsclaims.client.ui.FlatButton;
import net.succ.succsclaims.client.ui.FlatButton.Style;
import net.succ.succsclaims.network.TeamDataPayload;
import net.succ.succsclaims.network.TeamDataPayload.Member;
import net.succ.succsclaims.team.TeamRank;
import net.succ.succsclaims.team.TeamSettings;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Team management screen. It shows the TeamDataPayload the server keeps sending, and every button
 * runs the matching /teams command, so permissions and messages are exactly the same as typing it.
 * Server replies are shown in the footer, since chat is hidden behind the screen.
 *
 * Content is a list of rows (section titles, text, player rows, setting rows) that scrolls with
 * the mouse wheel. Widgets are only added for rows that are fully visible.
 */
public class TeamScreen extends Screen {
    private enum Tab {
        TEAM("Team"), MEMBERS("Members"), ALLIES("Allies"), SETTINGS("Protection");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    // Colors (ARGB)
    private static final int PANEL = 0xF2141518;
    private static final int PANEL_EDGE = 0xFF2A2C31;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int MUTED = 0xFF9A9DA3;
    private static final int FAINT = 0xFF6B6E73;
    private static final int SECTION = 0xFFE8C468;
    private static final int ROW_ALT = 0x0FFFFFFF;

    private static final int HEADER_H = 46;
    private static final int TABS_H = 20;
    private static final int FOOTER_H = 20;
    private static final int PAD = 12;

    private static final List<ChatFormatting> COLORS = Arrays.stream(ChatFormatting.values()).filter(ChatFormatting::isColor).toList();

    private record SettingText(String label, String description, Map<String, String> values) {}

    private static final Map<String, String> ACCESS = Map.of("public", "Everyone", "allies", "Allies", "members", "Members");
    private static final Map<String, String> ON_OFF = Map.of("true", "On", "false", "Off");
    private static final Map<String, SettingText> SETTINGS = Map.of(
            "block_edit", new SettingText("Building", "Breaking and placing blocks", ACCESS),
            "block_interact", new SettingText("Using blocks", "Chests, doors, buttons, machines", ACCESS),
            "entity_interact", new SettingText("Using entities", "Item frames, armor stands, animals, villagers", ACCESS),
            "attack_entities", new SettingText("Hurting entities", "Animals, item frames, minecarts (monsters are always fair game)", ACCESS),
            "explosions", new SettingText("Explosions", "Explosions can break blocks in your claims", ON_OFF),
            "mob_griefing", new SettingText("Mob griefing", "Endermen, ravagers etc. can change blocks", ON_OFF),
            "pvp", new SettingText("PvP", "Players can hurt each other in your claims", ON_OFF),
            "fake_players", new SettingText("Machines", "Create deployers and other fake players. Owner: act as whoever placed them",
                    Map.of("allow", "Allow", "check_owner", "Owner", "deny", "Deny")));

    /** Kept across openings so the screen reopens where you left it. */
    private static Tab tab = Tab.TEAM;
    @Nullable
    private static Component status;

    @Nullable
    private final Screen parent;
    private final Runnable listener = () -> minecraft.execute(this::refresh);

    private EditBox nameBox;
    @Nullable
    private String nameDraft;
    private boolean nameFocused;
    private Boolean wasPersonal;
    private int scroll;

    // Layout, set in init()
    private int px, py, pw, ph, contentTop, contentBottom, contentX, contentW;
    private List<Row> rows = List.of();
    private int contentHeight;

    /** One horizontal slice of the content. widgets may be null for rows that only draw. */
    private record Row(int height, RowPainter painter, @Nullable RowWidgets widgets) {}

    @FunctionalInterface
    private interface RowPainter {
        void paint(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY);
    }

    @FunctionalInterface
    private interface RowWidgets {
        void add(int x, int y, int w);
    }

    public TeamScreen(@Nullable Screen parent) {
        super(Component.literal("Team"));
        this.parent = parent;
    }

    /** Shows a server reply in the footer. Called by ClientSetup for system chat messages. */
    static void onSystemMessage(Component message) {
        status = message;
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void init() {
        ClientClaims.addTeamListener(listener);
        pw = Math.min(440, width - 16);
        ph = Math.min(330, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        contentTop = py + HEADER_H + TABS_H + 6;
        contentBottom = py + ph - FOOTER_H;
        contentX = px + PAD;
        contentW = pw - PAD * 2 - 6; // room for the scrollbar

        addRenderableWidget(new FlatButton(px + pw - 20, py + 6, 14, 14, Component.literal("✕"), Style.TAB, b -> onClose()));
        int tabW = (pw - PAD * 2) / Tab.values().length;
        TeamDataPayload data = ClientClaims.team();
        int accent = data != null ? data.color() : 0xFFFFFF;
        for (Tab t : Tab.values()) {
            addRenderableWidget(new FlatButton(px + PAD + t.ordinal() * tabW, py + HEADER_H, tabW, TABS_H,
                    Component.literal(t.label), Style.TAB, b -> switchTab(t)).selected(t == tab).accent(accent));
        }

        if (data != null && wasPersonal != null && wasPersonal != data.personal()) nameDraft = null; // joined or left a team
        if (data != null) wasPersonal = data.personal();
        rows = data == null ? List.of() : buildRows(data);
        contentHeight = rows.stream().mapToInt(Row::height).sum();
        scroll = Mth.clamp(scroll, 0, maxScroll());

        int y = contentTop - scroll;
        for (Row row : rows) {
            if (row.widgets() != null && y >= contentTop && y + row.height() <= contentBottom) {
                row.widgets().add(contentX, y, contentW);
            }
            y += row.height();
        }
        if (nameBox != null && nameFocused) setFocused(nameBox);
    }

    private void switchTab(Tab t) {
        saveDraft();
        tab = t;
        scroll = 0;
        rebuildWidgets();
    }

    private void refresh() {
        if (minecraft.screen != this) return;
        saveDraft();
        rebuildWidgets();
    }

    private void saveDraft() {
        if (nameBox != null) {
            nameDraft = nameBox.getValue();
            nameFocused = nameBox.isFocused();
        }
        nameBox = null;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (contentBottom - contentTop));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll() == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int next = Mth.clamp(scroll - (int) (scrollY * 22), 0, maxScroll());
        if (next != scroll) {
            scroll = next;
            saveDraft();
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void removed() {
        ClientClaims.removeTeamListener(listener);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- rows per tab

    private List<Row> buildRows(TeamDataPayload data) {
        List<Row> list = new ArrayList<>();
        switch (tab) {
            case TEAM -> teamRows(data, list);
            case MEMBERS -> memberRows(data, list);
            case ALLIES -> allyRows(data, list);
            case SETTINGS -> settingRows(data, list);
        }
        list.add(spacer(6));
        return list;
    }

    private void teamRows(TeamDataPayload data, List<Row> list) {
        boolean officer = data.myRank().isAtLeast(TeamRank.OFFICER);
        boolean owner = data.myRank() == TeamRank.OWNER;

        if (data.personal()) {
            list.add(text("You're playing solo. Create a team to share claims, claim limits and protection "
                    + "with friends. Your claims come with you.", MUTED));
            list.add(section("Create a team"));
            list.add(nameRow("Team name", "Create", Style.PRIMARY, true, data, "teams create "));
            list.add(section("Invites"));
            if (data.invites().isEmpty()) {
                list.add(text("No invites yet. Ask a team's owner or an officer to invite you.", FAINT));
            }
            for (int i = 0; i < data.invites().size(); i++) {
                String team = data.invites().get(i);
                int index = i;
                list.add(new Row(22, (g, x, y, w, mx, my) -> {
                    stripe(g, x, y, w, index);
                    g.drawString(font, team, x + 4, y + 7, TEXT);
                }, (x, y, w) -> addRenderableWidget(new FlatButton(x + w - 60, y + 2, 58, 18,
                        Component.literal("Join"), Style.PRIMARY, b -> run("teams join " + team)))));
            }
            return;
        }

        list.add(section("Name"));
        list.add(nameRow("Team name", "Save", Style.PRIMARY, officer, data, "teams rename "));
        list.add(section("Color"));
        list.add(new Row(24, (g, x, y, w, mx, my) -> {}, (x, y, w) -> {
            int size = Math.min(18, (w - (COLORS.size() - 1) * 3) / COLORS.size());
            for (int i = 0; i < COLORS.size(); i++) {
                ChatFormatting color = COLORS.get(i);
                int rgb = color.getColor() == null ? 0xFFFFFF : color.getColor();
                addRenderableWidget(new Swatch(x + i * (size + 3), y + 2, size, rgb, rgb == data.color(),
                        b -> run("teams color " + color.getName()))).active = officer;
            }
        }));
        if (!officer) list.add(text("Only officers and the owner can change the name and color.", FAINT));

        list.add(section("Leave"));
        if (owner && data.members().size() > 1) {
            list.add(text("You own this team. Give it to someone on the Members tab before leaving, or disband it.", FAINT));
        }
        list.add(new Row(24, (g, x, y, w, mx, my) -> {}, (x, y, w) -> {
            int bx = x;
            if (!owner || data.members().size() == 1) {
                addRenderableWidget(new FlatButton(bx, y + 2, 100, 20, Component.literal("Leave team"), Style.NORMAL,
                        b -> confirm("Leave " + data.name() + "?", "Claims you made stay with the team.", "teams leave")));
                bx += 106;
            }
            if (owner) {
                addRenderableWidget(new FlatButton(bx, y + 2, 100, 20, Component.literal("Disband team"), Style.DANGER,
                        b -> confirm("Disband " + data.name() + "?", "All of the team's claims will be unclaimed. This can't be undone.",
                                "teams disband")));
            }
        }));
    }

    private void memberRows(TeamDataPayload data, List<Row> list) {
        boolean owner = data.myRank() == TeamRank.OWNER;
        boolean officer = data.myRank().isAtLeast(TeamRank.OFFICER);
        String me = minecraft.getUser().getName();
        long online = data.members().stream().filter(Member::online).count();

        list.add(section("Members · " + data.members().size() + " (" + online + " online)"));
        for (int i = 0; i < data.members().size(); i++) {
            Member m = data.members().get(i);
            int index = i;
            boolean self = m.name().equals(me);
            boolean canKick = officer && !self && m.rank() != TeamRank.OWNER && (owner || m.rank() == TeamRank.MEMBER);
            boolean canManage = owner && !self;
            list.add(new Row(24, (g, x, y, w, mx, my) -> {
                stripe(g, x, y, w, index);
                playerLine(g, x + 4, y + 6, m.name(), m.online(), m.rank(), self);
            }, (!canKick && !canManage) ? null : (x, y, w) -> {
                int bx = x + w - 2;
                if (canManage) {
                    bx -= 74;
                    addRenderableWidget(new FlatButton(bx, y + 3, 72, 18, Component.literal("Make owner"), Style.NORMAL,
                            b -> confirm("Give the team to " + m.name() + "?", "You'll become an officer.", "teams transfer " + m.name())));
                    boolean isOfficer = m.rank() == TeamRank.OFFICER;
                    bx -= 58;
                    addRenderableWidget(new FlatButton(bx, y + 3, 56, 18, Component.literal(isOfficer ? "Demote" : "Promote"),
                            Style.NORMAL, b -> run("teams " + (isOfficer ? "demote " : "promote ") + m.name()))
                            .tooltip(isOfficer ? "Make a regular member" : "Officers can invite, kick members, unclaim, forceload and change settings"));
                }
                if (canKick) {
                    bx -= 42;
                    addRenderableWidget(new FlatButton(bx, y + 3, 40, 18, Component.literal("Kick"), Style.DANGER,
                            b -> confirm("Kick " + m.name() + "?", "They can rejoin if they're invited again.", "teams kick " + m.name())));
                }
            }));
        }

        list.add(spacer(6));
        list.add(section("Invite players"));
        if (data.personal()) {
            list.add(text("Create a team on the Team tab first, then invite players here.", FAINT));
            return;
        }
        if (!officer) {
            list.add(text("Only officers and the owner can invite players.", FAINT));
            return;
        }
        List<String> invitable = data.onlinePlayers().stream()
                .filter(n -> data.members().stream().noneMatch(m -> m.name().equals(n))).toList();
        if (invitable.isEmpty()) list.add(text("Nobody else is online right now.", FAINT));
        for (int i = 0; i < invitable.size(); i++) {
            String name = invitable.get(i);
            int index = i;
            list.add(new Row(24, (g, x, y, w, mx, my) -> {
                stripe(g, x, y, w, index);
                playerLine(g, x + 4, y + 6, name, true, null, false);
            }, (x, y, w) -> addRenderableWidget(new FlatButton(x + w - 62, y + 3, 60, 18, Component.literal("Invite"),
                    Style.PRIMARY, b -> run("teams invite " + name)))));
        }
    }

    private void allyRows(TeamDataPayload data, List<Row> list) {
        boolean officer = data.myRank().isAtLeast(TeamRank.OFFICER);
        list.add(text("Allies get whatever you set to \"Allies\" on the Protection tab. Team members always have full access.", MUTED));

        list.add(section("Allies · " + data.allies().size()));
        if (data.allies().isEmpty()) list.add(text("No allies yet.", FAINT));
        for (int i = 0; i < data.allies().size(); i++) {
            String name = data.allies().get(i);
            int index = i;
            boolean online = data.onlinePlayers().contains(name);
            list.add(new Row(24, (g, x, y, w, mx, my) -> {
                stripe(g, x, y, w, index);
                playerLine(g, x + 4, y + 6, name, online, null, false);
            }, !officer ? null : (x, y, w) -> addRenderableWidget(new FlatButton(x + w - 62, y + 3, 60, 18,
                    Component.literal("Remove"), Style.DANGER, b -> run("teams ally remove " + name)))));
        }

        list.add(spacer(6));
        list.add(section("Add an ally"));
        if (!officer) {
            list.add(text("Only officers and the owner can change allies.", FAINT));
            return;
        }
        List<String> addable = data.onlinePlayers().stream()
                .filter(n -> !data.allies().contains(n))
                .filter(n -> data.members().stream().noneMatch(m -> m.name().equals(n))).toList();
        if (addable.isEmpty()) list.add(text("Nobody else is online right now.", FAINT));
        for (int i = 0; i < addable.size(); i++) {
            String name = addable.get(i);
            int index = i;
            list.add(new Row(24, (g, x, y, w, mx, my) -> {
                stripe(g, x, y, w, index);
                playerLine(g, x + 4, y + 6, name, true, null, false);
            }, (x, y, w) -> addRenderableWidget(new FlatButton(x + w - 62, y + 3, 60, 18, Component.literal("Add"),
                    Style.PRIMARY, b -> run("teams ally add " + name)))));
        }
    }

    private void settingRows(TeamDataPayload data, List<Row> list) {
        boolean officer = data.myRank().isAtLeast(TeamRank.OFFICER);
        list.add(text(officer
                ? "Who can do what in your claims. Team members can always do everything."
                : "Only officers and the owner can change these.", officer ? MUTED : FAINT));
        int index = 0;
        for (TeamSettings.Setting setting : TeamSettings.ALL) {
            SettingText info = SETTINGS.getOrDefault(setting.key(), new SettingText(setting.key(), setting.description(), Map.of()));
            String current = data.settings().getOrDefault(setting.key(), "");
            int i = index++;
            list.add(new Row(32, (g, x, y, w, mx, my) -> {
                stripe(g, x, y, w, i);
                g.drawString(font, info.label(), x + 4, y + 5, TEXT);
                int textW = w - segmentsWidth(setting) - 14;
                List<FormattedCharSequence> lines = font.split(Component.literal(info.description()), textW);
                if (!lines.isEmpty()) g.drawString(font, lines.get(0), x + 4, y + 17, FAINT);
            }, (x, y, w) -> {
                int segW = segmentWidth(setting);
                int sx = x + w - segmentsWidth(setting) - 2;
                for (String value : setting.values()) {
                    addRenderableWidget(new FlatButton(sx, y + 7, segW, 18,
                            Component.literal(info.values().getOrDefault(value, value)), Style.NORMAL,
                            b -> run("teams settings " + setting.key() + " " + value))
                            .selected(value.equals(current)).accent(data.color()).enabled(officer && !value.equals(current)));
                    sx += segW + 2;
                }
            }));
        }
    }

    private static int segmentWidth(TeamSettings.Setting setting) {
        return setting.values().size() == 2 ? 40 : 58;
    }

    private static int segmentsWidth(TeamSettings.Setting setting) {
        return setting.values().size() * (segmentWidth(setting) + 2) - 2;
    }

    // ---------------------------------------------------------------- row helpers

    private Row section(String title) {
        return new Row(20, (g, x, y, w, mx, my) -> {
            g.drawString(font, title, x, y + 8, SECTION);
            int lineX = x + font.width(title) + 6;
            if (lineX < x + w) g.fill(lineX, y + 12, x + w, y + 13, 0x33FFFFFF);
        }, null);
    }

    private Row text(String text, int color) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), contentW - 4);
        return new Row(lines.size() * 10 + 6, (g, x, y, w, mx, my) -> {
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + 4 + i * 10, color);
        }, null);
    }

    private static Row spacer(int height) {
        return new Row(height, (g, x, y, w, mx, my) -> {}, null);
    }

    /** A text box with a button next to it, e.g. team name + Create. The command gets the typed text appended. */
    private Row nameRow(String hint, String buttonText, Style style, boolean enabled, TeamDataPayload data, String command) {
        return new Row(26, (g, x, y, w, mx, my) -> {}, (x, y, w) -> {
            nameBox = new EditBox(font, x + 1, y + 3, w - 92, 18, Component.literal(hint));
            nameBox.setMaxLength(32);
            nameBox.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
            nameBox.setValue(nameDraft != null ? nameDraft : data.personal() ? "" : data.name());
            nameBox.setEditable(enabled);
            addRenderableWidget(nameBox);
            addRenderableWidget(new FlatButton(x + w - 86, y + 3, 86, 18, Component.literal(buttonText), style, b -> {
                String name = nameBox.getValue().trim();
                if (name.isEmpty() || (!data.personal() && name.equals(data.name()))) return;
                nameDraft = null;
                run(command + name);
            }).enabled(enabled));
        });
    }

    private static void stripe(GuiGraphics g, int x, int y, int w, int index) {
        if (index % 2 == 0) g.fill(x, y, x + w, y + 22, ROW_ALT);
    }

    /** Face, name, rank badge and online dot. */
    private void playerLine(GuiGraphics g, int x, int y, String name, boolean online, @Nullable TeamRank rank, boolean self) {
        PlayerInfo info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(name);
        if (info != null) PlayerFaceRenderer.draw(g, info.getSkin(), x, y - 2, 12);
        else PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y - 2, 12);
        int nx = x + 17;
        g.drawString(font, name, nx, y, online ? TEXT : MUTED);
        nx += font.width(name) + 5;
        if (self) {
            g.drawString(font, "(you)", nx, y, FAINT);
            nx += font.width("(you)") + 5;
        }
        if (rank != null && rank != TeamRank.MEMBER) {
            String label = rank == TeamRank.OWNER ? "OWNER" : "OFFICER";
            int bw = font.width(label) + 6;
            g.fill(nx, y - 2, nx + bw, y + 9, rank == TeamRank.OWNER ? 0xFF7A5C00 : 0xFF105A66);
            g.drawString(font, label, nx + 3, y, TEXT, false);
            nx += bw + 5;
        }
        g.fill(nx, y + 2, nx + 4, y + 6, online ? 0xFF4CD964 : 0xFF55585E);
    }

    // ---------------------------------------------------------------- rendering

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        TeamDataPayload data = ClientClaims.team();
        int accent = 0xFF000000 | (data != null ? data.color() : 0xFFFFFF);

        // Panel
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.renderOutline(px, py, pw, ph, PANEL_EDGE);
        g.fill(px, py, px + pw, py + 3, accent);
        g.fill(px + PAD, py + HEADER_H + TABS_H, px + pw - PAD, py + HEADER_H + TABS_H + 1, 0x33FFFFFF);

        if (data == null) {
            g.drawCenteredString(font, "Waiting for the server...", width / 2, py + 18, TEXT);
            g.drawCenteredString(font, "The server needs Succs Claims installed.", width / 2, contentTop + 20, MUTED);
            return;
        }
        renderHeader(g, data, accent);

        // Content, clipped to its area
        g.enableScissor(px + 1, contentTop, px + pw - 1, contentBottom);
        int y = contentTop - scroll;
        for (Row row : rows) {
            if (y + row.height() > contentTop && y < contentBottom) row.painter().paint(g, contentX, y, contentW, mouseX, mouseY);
            y += row.height();
        }
        g.disableScissor();

        // Scrollbar
        if (maxScroll() > 0) {
            int trackH = contentBottom - contentTop;
            int thumbH = Math.max(20, trackH * trackH / contentHeight);
            int thumbY = contentTop + (trackH - thumbH) * scroll / maxScroll();
            int sx = px + pw - PAD + 2;
            g.fill(sx, contentTop, sx + 3, contentBottom, 0x22FFFFFF);
            g.fill(sx, thumbY, sx + 3, thumbY + thumbH, 0x88FFFFFF);
        }

        // Footer: last server reply
        g.fill(px + 1, contentBottom, px + pw - 1, contentBottom + 1, 0x22FFFFFF);
        if (status != null) {
            List<FormattedCharSequence> lines = font.split(status, pw - PAD * 2);
            if (!lines.isEmpty()) g.drawString(font, lines.get(0), px + PAD, contentBottom + 6, TEXT);
        } else {
            g.drawString(font, "Scroll for more · Esc to close", px + PAD, contentBottom + 6, FAINT);
        }
    }

    private void renderHeader(GuiGraphics g, TeamDataPayload data, int accent) {
        g.pose().pushPose();
        g.pose().translate(px + PAD, py + 11, 0);
        g.pose().scale(1.5F, 1.5F, 1F);
        g.drawString(font, data.name(), 0, 0, accent);
        g.pose().popPose();
        String subtitle = data.personal() ? "Solo · not in a team"
                : "Team · " + data.members().size() + (data.members().size() == 1 ? " member" : " members")
                + " · you're " + data.myRank().key();
        g.drawString(font, subtitle, px + PAD, py + 28, MUTED);

        int barW = 110;
        int bx = px + pw - PAD - barW - 18;
        usageBar(g, bx, py + 9, barW, "Claims", data.claims(), data.maxClaims(), accent);
        usageBar(g, bx, py + 27, barW, "Forceloaded", data.forceloaded(), data.maxForceloaded(), 0xFFFFD54F);
    }

    private void usageBar(GuiGraphics g, int x, int y, int w, String label, int used, int max, int color) {
        String value = used + "/" + max;
        g.drawString(font, label, x, y, MUTED, false);
        g.drawString(font, value, x + w - font.width(value), y, TEXT, false);
        g.fill(x, y + 10, x + w, y + 13, 0xFF2A2C31);
        int filled = max <= 0 ? 0 : (int) ((long) w * Math.min(used, max) / max);
        g.fill(x, y + 10, x + filled, y + 13, used >= max && max > 0 ? 0xFFE05555 : color);
    }

    // ---------------------------------------------------------------- actions

    private void run(String command) {
        status = Component.literal("...").withStyle(ChatFormatting.GRAY);
        minecraft.player.connection.sendCommand(command);
    }

    private void confirm(String question, String detail, String command) {
        saveDraft();
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) run(command);
            minecraft.setScreen(this);
        }, Component.literal(question), Component.literal(detail)));
    }

    /** A clickable color square. */
    private static class Swatch extends FlatButton {
        private final int rgb;
        private final boolean current;

        Swatch(int x, int y, int size, int rgb, boolean current, OnPress onPress) {
            super(x, y, size, size, Component.empty(), Style.NORMAL, onPress);
            this.rgb = rgb;
            this.current = current;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, 0xFF000000 | rgb);
            if (current) {
                g.renderOutline(x - 2, y - 2, width + 4, height + 4, 0xFFFFFFFF);
            } else if (isHoveredOrFocused() && active) {
                g.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xAAFFFFFF);
            }
        }
    }
}
