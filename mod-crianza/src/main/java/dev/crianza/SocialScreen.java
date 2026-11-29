package dev.crianza;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

public final class SocialScreen extends Screen {
    private static final int W = 360;
    private static final int H = 248;
    private static String tab = "amigos";

    private final List<Hit> hits = new ArrayList<>();
    private EditBox nameBox;
    private EditBox pointsBox;
    private EditBox groupBox;
    private EditBox memberBox;
    private EditBox talkBox;
    private int left;
    private int top;
    private int scroll;
    private int hoverX = Integer.MIN_VALUE;
    private int hoverY = Integer.MIN_VALUE;

    public SocialScreen() {
        super(Component.literal("Crianza"));
    }

    public static boolean friendsOpen() {
        return Minecraft.getInstance().screen instanceof SocialScreen && "amigos".equals(tab);
    }

    @Override
    protected void init() {
        left = (this.width - W) / 2;
        top = (this.height - H) / 2;
        nameBox = box("Nombre", 16);
        pointsBox = box("Cantidad", 9);
        pointsBox.setFilter(text -> text.chars().allMatch(Character::isDigit));
        groupBox = box("Grupo", 16);
        memberBox = box("Miembro", 16);
        talkBox = box("Mensaje", 80);
        addWidget(nameBox);
        addWidget(pointsBox);
        addWidget(groupBox);
        addWidget(memberBox);
        addWidget(talkBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        hoverX = mouseX;
        hoverY = mouseY;
        hits.clear();
        renderBackground(graphics, mouseX, mouseY, delta);
        chrome(graphics, left, top, W, H);
        graphics.drawString(font, "Crianza", left + 8, top + 4, 0xFFF7FBFF, false);
        button(graphics, left + W - 48, top + 3, 26, 12, "AFK", false, "afk", "");
        button(graphics, left + W - 20, top + 3, 12, 12, "x", false, "close", "");
        int tabW = (W - 20) / 3;
        button(graphics, left + 6, top + 18, tabW, 14, "Amigos", "amigos".equals(tab), "tab", "amigos");
        button(graphics, left + 10 + tabW, top + 18, tabW, 14, "Chat", "chat".equals(tab), "tab", "chat");
        button(graphics, left + 14 + tabW * 2, top + 18, tabW, 14, "Grupo", "grupo".equals(tab), "tab", "grupo");
        if ("amigos".equals(tab)) drawFriends(graphics);
        else if ("chat".equals(tab)) drawChat(graphics);
        else drawGroup(graphics);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Hit hit : hits) {
                if (!hit.contains(mouseX, mouseY)) continue;
                run(hit);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= left && mouseX < left + W && mouseY >= top && mouseY < top + H) {
            scroll += scrollY > 0 ? -1 : 1;
            if (scroll < 0) scroll = 0;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (typing() && (key == GLFW.GLFW_KEY_E || key == GLFW.GLFW_KEY_X || minecraft.options.keyInventory.matches(key, scancode))) {
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (nameBox.isFocused()) addFriend();
            else if (memberBox.isFocused()) addMember();
            else if (groupBox.isFocused()) createGroup();
            else if (talkBox.isFocused()) sendGroup();
            return true;
        }
        return super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void drawFriends(GuiGraphics graphics) {
        hide(groupBox);
        hide(memberBox);
        hide(talkBox);
        List<Friend> friends = friends();
        int visible = 5;
        int max = Math.max(0, friends.size() - visible);
        if (scroll > max) scroll = max;
        int here = 0;
        int away = 0;
        for (Friend friend : friends) {
            if (friend.state == 1) here++;
            else if (friend.state == 2) away++;
        }
        String count = friends.isEmpty() ? "Agrega a alguien abajo" : here + " aquí · " + away + " en otro mundo";
        graphics.drawString(font, count, left + 8, top + 38, 0xFFD0D0D0, false);
        for (int i = 0; i < Math.min(visible, friends.size() - scroll); i++) {
            Friend friend = friends.get(scroll + i);
            int rowY = top + 52 + i * 26;
            int dot = switch (friend.state) {
                case 1 -> 0xFF5DDC6A;
                case 2 -> 0xFFE6C15A;
                default -> 0xFF8A8A92;
            };
            graphics.fill(left + 8, rowY + 5, left + 12, rowY + 9, dot);
            graphics.drawString(font, font.plainSubstrByWidth(friend.name, 150), left + 16, rowY + 2, 0xFFEFEFEF, false);
            graphics.drawString(font, font.plainSubstrByWidth(friend.status, 150), left + 16, rowY + 12, 0xFFB4B4B4, false);
            int bx = left + W - 16;
            button(graphics, bx - 16, rowY + 4, 16, 16, "x", false, "remove", friend.name);
            bx -= 18;
            button(graphics, bx - 36, rowY + 4, 36, 16, "Pagar", false, "pay", friend.name);
            bx -= 38;
            button(graphics, bx - 28, rowY + 4, 28, 16, "Tpa", false, "tpa", friend.name);
            bx -= 30;
            if (friend.state != 0) button(graphics, bx - 28, rowY + 4, 28, 16, "Msg", false, "msg", friend.name);
            graphics.fill(left + 8, rowY + 25, left + W - 8, rowY + 26, 0xFF2E2E32);
        }
        int fieldY = top + H - 40;
        place(nameBox, left + 8, fieldY, W - 78, 16, graphics);
        button(graphics, left + W - 66, fieldY, 56, 16, "Añadir", false, "add", "");
        place(pointsBox, left + 8, fieldY + 18, 72, 16, graphics);
        graphics.drawString(font, "Pokedólares", left + 86, fieldY + 22, 0xFFD0D0D0, false);
    }

    private void drawChat(GuiGraphics graphics) {
        hide(nameBox);
        hide(pointsBox);
        hide(groupBox);
        hide(memberBox);
        hide(talkBox);
        List<ChatLog.Line> lines = new ArrayList<>();
        for (ChatLog.Line line : ChatLog.lines()) {
            if (!"privado".equals(line.channel())) lines.add(line);
        }
        int visible = 12;
        int max = Math.max(0, lines.size() - visible);
        if (scroll > max) scroll = max;
        int start = Math.max(0, lines.size() - visible - scroll);
        graphics.drawString(font, lines.isEmpty() ? "El chat del juego se guarda aquí" : lines.size() + " mensajes", left + 8, top + 38, 0xFFD0D0D0, false);
        for (int i = 0; i < visible && start + i < lines.size(); i++) {
            ChatLog.Line line = lines.get(start + i);
            int color = switch (line.channel()) {
                case "clan" -> 0xFFE6C15A;
                case "general" -> 0xFFEFEFEF;
                default -> 0xFFB4B4B4;
            };
            graphics.drawString(font, font.plainSubstrByWidth(line.text(), W - 16), left + 8, top + 54 + i * 14, color, false);
        }
    }

    private void drawGroup(GuiGraphics graphics) {
        hide(nameBox);
        hide(pointsBox);
        List<SocialGroups.Group> groups = SocialGroups.groups();
        SocialGroups.Group current = SocialGroups.selected();
        graphics.drawString(font, "Al invitar, entran y ven a todo el grupo", left + 8, top + 38, 0xFFD0D0D0, false);
        place(groupBox, left + 8, top + 52, 220, 16, graphics);
        button(graphics, left + 234, top + 52, 56, 16, "Crear", false, "create", "");
        int gx = left + 8;
        for (int i = 0; i < groups.size() && i < 4; i++) {
            SocialGroups.Group group = groups.get(i);
            int width = Math.min(80, font.width(group.name()) + 10);
            button(graphics, gx, top + 72, width, 14, group.name(), group == current, "pick", Integer.toString(i));
            gx += width + 4;
        }
        if (current == null) {
            hide(memberBox);
            hide(talkBox);
            graphics.drawString(font, "Crea el grupo y agrega a quienes también lo tengan", left + 8, top + 96, 0xFFEFEFEF, false);
            return;
        }
        graphics.drawString(font, current.name(), left + 8, top + 90, 0xFFD0D0D0, false);
        place(memberBox, left + 8, top + 104, 150, 16, graphics);
        button(graphics, left + 164, top + 104, 64, 16, "Invitar", false, "member", "");
        int mx = left + 8;
        int my = top + 124;
        for (String member : current.members()) {
            int width = Math.min(120, font.width(member) + 18);
            if (mx + width > left + W - 8) {
                mx = left + 8;
                my += 16;
            }
            button(graphics, mx, my, width, 14, member, false, "unmember", member);
            mx += width + 3;
        }
        List<ChatLog.Line> messages = SocialGroups.messages();
        int visible = 4;
        int max = Math.max(0, messages.size() - visible);
        if (scroll > max) scroll = max;
        int start = Math.max(0, messages.size() - visible - scroll);
        if (messages.isEmpty()) {
            graphics.drawString(font, "Todavía no hay mensajes privados", left + 8, top + 140, 0xFFB4B4B4, false);
        } else {
            for (int i = 0; i < visible && start + i < messages.size(); i++) {
                graphics.drawString(font, font.plainSubstrByWidth(messages.get(start + i).text(), W - 16), left + 8, top + 140 + i * 14, 0xFFEFEFEF, false);
            }
        }
        place(talkBox, left + 8, top + H - 24, W - 78, 16, graphics);
        button(graphics, left + W - 66, top + H - 24, 56, 16, "Enviar", false, "send", "");
    }

    private void run(Hit hit) {
        switch (hit.action) {
            case "close" -> onClose();
            case "afk" -> command("afk");
            case "tab" -> {
                tab = hit.arg;
                scroll = 0;
                blur();
            }
            case "add" -> addFriend();
            case "remove" -> PanelMemory.removeFriend(hit.arg);
            case "msg" -> {
                if (safe(hit.arg)) minecraft.setScreen(new ChatScreen("/msg " + hit.arg + " "));
            }
            case "tpa" -> command("tpa " + hit.arg);
            case "pay" -> pay(hit.arg);
            case "create" -> createGroup();
            case "send" -> sendGroup();
            case "pick" -> SocialGroups.select(Integer.parseInt(hit.arg));
            case "member" -> {
                if (SocialGroups.addMember(memberBox.getValue())) memberBox.setValue("");
            }
            case "unmember" -> SocialGroups.removeMember(hit.arg);
            default -> {
                return;
            }
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void addFriend() {
        if (PanelMemory.addFriend(nameBox.getValue())) nameBox.setValue("");
    }

    private void addMember() {
        if (SocialGroups.addMember(memberBox.getValue())) memberBox.setValue("");
    }

    private void createGroup() {
        if (SocialGroups.add(groupBox.getValue(), "general")) groupBox.setValue("");
    }

    private void sendGroup() {
        SocialGroups.Group group = SocialGroups.selected();
        if (group == null) return;
        GroupMail.send(group.name(), group.members(), talkBox.getValue());
        talkBox.setValue("");
    }

    private void pay(String name) {
        if (!safe(name)) return;
        String amount = pointsBox.getValue().trim();
        if (!amount.matches("[1-9][0-9]{0,8}")) return;
        command("pay " + name + " pokedolares " + amount);
    }

    private void command(String body) {
        if (body.startsWith("tpa ") && !safe(body.substring(4))) return;
        if (minecraft.player != null) minecraft.player.connection.sendCommand(body);
    }

    private List<Friend> friends() {
        List<Friend> rows = new ArrayList<>();
        var connection = minecraft.getConnection();
        for (String name : PanelMemory.friendNames()) {
            PlayerInfo listed = find(connection == null ? List.of() : connection.getListedOnlinePlayers(), name);
            PlayerInfo known = find(connection == null ? List.of() : connection.getOnlinePlayers(), name);
            String world = NetworkWorlds.worldOf(name);
            if (world == null) world = FriendLookup.world(name);
            String here = NetworkWorlds.here();
            if (here.isBlank()) here = FriendLookup.here();
            Boolean net = FriendLookup.online(name);
            if (Boolean.FALSE.equals(net) && listed == null && world == null) {
                rows.add(new Friend(name, 0, "Desconectado"));
            } else if (world != null) {
                boolean same = !here.isBlank() && world.equalsIgnoreCase(here);
                if (same || (listed != null && here.isBlank())) {
                    String ping = listed == null ? "" : " · " + Math.max(0, listed.getLatency()) + " ms";
                    rows.add(new Friend(name, 1, "En " + NetworkWorlds.label(world) + ping));
                } else {
                    rows.add(new Friend(name, 2, "En " + NetworkWorlds.label(world)));
                }
            } else if (listed != null) {
                String place = here.isBlank() ? "En línea" : "En " + NetworkWorlds.label(here);
                rows.add(new Friend(name, 1, place + " · " + Math.max(0, listed.getLatency()) + " ms"));
            } else if (Boolean.TRUE.equals(net) || (known != null && !NetworkWorlds.known())) {
                rows.add(new Friend(name, 2, "Conectado · otro mundo"));
            } else {
                rows.add(new Friend(name, 0, "Desconectado"));
            }
        }
        rows.sort(Comparator.comparingInt((Friend row) -> row.state == 0 ? 2 : row.state == 2 ? 1 : 0)
            .thenComparing(row -> row.name, String.CASE_INSENSITIVE_ORDER));
        return rows;
    }

    private static PlayerInfo find(Iterable<PlayerInfo> players, String name) {
        for (PlayerInfo info : players) {
            GameProfile profile = info.getProfile();
            if (profile != null && profile.getName() != null && profile.getName().equalsIgnoreCase(name)) return info;
        }
        return null;
    }

    private EditBox box(String hint, int max) {
        EditBox box = new EditBox(font, 0, 0, 80, 16, Component.literal(hint));
        box.setMaxLength(max);
        box.setHint(Component.literal(hint));
        box.setVisible(false);
        return box;
    }

    private void place(EditBox box, int x, int y, int width, int height, GuiGraphics graphics) {
        box.setX(x);
        box.setY(y);
        box.setWidth(width);
        box.setHeight(height);
        box.setVisible(true);
        box.render(graphics, hoverX, hoverY, 0);
    }

    private void hide(EditBox box) {
        box.setVisible(false);
        box.setFocused(false);
    }

    private void blur() {
        nameBox.setFocused(false);
        pointsBox.setFocused(false);
        groupBox.setFocused(false);
        memberBox.setFocused(false);
        talkBox.setFocused(false);
    }

    private boolean typing() {
        return nameBox.isFocused() || pointsBox.isFocused() || groupBox.isFocused() || memberBox.isFocused() || talkBox.isFocused();
    }

    private static boolean safe(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    private void chrome(GuiGraphics graphics, int px, int py, int width, int height) {
        graphics.fill(px, py, px + width, py + height, 0xFF1C1C1E);
        graphics.fill(px + 1, py + 1, px + width - 1, py + height - 1, 0xFF3C3C42);
        graphics.fill(px + 1, py + 1, px + width - 1, py + 15, 0xFF4A4A50);
        graphics.fill(px + 1, py + 1, px + width - 1, py + 2, 0xFF8A8A92);
        graphics.fill(px + 1, py + 1, px + 2, py + 15, 0xFF6E6E76);
        graphics.fill(px + 1, py + 15, px + width - 1, py + 16, 0xFF2A2A2E);
    }

    private void button(GuiGraphics graphics, int bx, int by, int bw, int bh, String text, boolean selected, String action, String arg) {
        boolean hover = hoverX >= bx && hoverX < bx + bw && hoverY >= by && hoverY < by + bh;
        int fill = selected ? 0xFF6E6E76 : hover ? 0xFF62626A : 0xFF4A4A50;
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF2A2A2E);
        graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, fill);
        graphics.fill(bx + 1, by + 1, bx + bw - 1, by + 2, selected ? 0xFFE6E6E6 : hover ? 0xFFB4B4BC : 0xFF8A8A92);
        graphics.fill(bx + 1, by + bh - 2, bx + bw - 1, by + bh - 1, 0xFF2E2E32);
        if (selected) graphics.fill(bx + 1, by + 2, bx + 3, by + bh - 1, 0xFFE6E6E6);
        int textX = bx + (bw - font.width(text)) / 2;
        graphics.drawString(font, text, Math.max(bx + 2, textX), by + (bh - 8) / 2, 0xFFEFEFEF, false);
        hits.add(new Hit(bx, by, bw, bh, action, arg));
    }

    private record Hit(int x, int y, int w, int h, String action, String arg) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }
    }

    private record Friend(String name, int state, String status) {}
}
