package com.mcking.stonespeaker;

import java.util.ArrayList;
import java.util.List;

import com.mcking.stonespeaker.client.ClientPlayback;
import com.mcking.stonespeaker.client.ClientSpeakerStates;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** 讲解石 / 颂美铃右键打开的控制面板界面。 */
public class SpeakerScreen extends Screen {
    private static final int PANEL_W = 320;
    private static final int PANEL_H = 200;
    private static final int ROW_H = 14;
    private static final String[] PLAY_MODES = {"list", "single", "shuffle"};
    private static final String[] ACTION_MODES = {"open_gui", "toggle_switch", "toggle_play", "next", "disabled"};
    private static final String[] REDSTONE_MODES = {"toggle_switch", "toggle_play", "next", "disabled"};

    private static final int COLOR_PANEL = 0xFF3B3B42;
    private static final int COLOR_BORDER = 0xFF15151A;
    private static final int COLOR_LIST = 0xFF26262C;
    private static final int COLOR_ROW = 0xFF474750;
    private static final int COLOR_ROW_BORDER = 0xFF1A1A20;
    private static final int COLOR_TEXT = 0xFFEDEDED;
    private static final int COLOR_TEXT_DIM = 0xFFB0B0B0;

    private final BlockPos pos;
    private String titleKey = "block.explainationstone.stone_speaker";
    private String name = "";
    private final List<String> playlist = new ArrayList<>();
    private String playMode = "list";
    private String actionMode = "open_gui";
    private String redstoneMode = "toggle_switch";
    private int range = 16;
    private boolean locked = false;
    private boolean particles = true;
    private boolean hasUsb = false;
    private String usbName = "";
    private String ownerName = "";
    private int scroll = 0;
    private int dragging = -1;
    private double dragMouseY;
    private double dragDrawY;

    private EditBox nameBox;
    private EditBox usbNameBox;
    private Button redstoneBtn;
    private Button actionBtn;
    private Button playModeBtn;
    private Button ejectBtn;
    private Button prevBtn;
    private Button pauseBtn;
    private Button nextBtn;
    private Button closeBtn;
    private ToggleSwitch lockToggle;
    private ToggleSwitch particleToggle;
    private VolumeSlider volumeSlider;

    public SpeakerScreen(BlockPos pos) {
        super(Component.translatable("screen.explainationstone.speaker"));
        this.pos = pos;
        SpeakerGuiStatePayload cached = ClientSpeakerStates.get(pos);
        if (cached != null) {
            applyState(cached);
        }
    }

    public BlockPos getPos() {
        return this.pos;
    }

    private int panelLeft() {
        return (this.width - PANEL_W) / 2;
    }

    private int panelTop() {
        return (this.height - PANEL_H) / 2;
    }

    private int listTop() {
        return panelTop() + 100;
    }

    private int listHeight() {
        return 88;
    }

    private int visibleRows() {
        return listHeight() / ROW_H;
    }

    @Override
    protected void init() {
        int px = panelLeft();
        int py = panelTop();

        this.nameBox = new EditBox(this.font, px + 70, py + 6, 92, 18,
                Component.translatable("screen.explainationstone.speaker.name"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setValue(this.name);
        this.addRenderableWidget(this.nameBox);

        this.redstoneBtn = Button.builder(Component.empty(), b -> {
            this.redstoneMode = cycle(REDSTONE_MODES, this.redstoneMode);
            refreshWidgets();
            sendApply();
        }).bounds(px + 70, py + 28, 100, 18).build();
        this.addRenderableWidget(this.redstoneBtn);

        this.actionBtn = Button.builder(Component.empty(), b -> {
            this.actionMode = cycle(ACTION_MODES, this.actionMode);
            refreshWidgets();
            sendApply();
        }).bounds(px + 70, py + 52, 100, 18).build();
        this.addRenderableWidget(this.actionBtn);

        this.usbNameBox = new EditBox(this.font, px + 44, py + 80, 82, 16,
                Component.translatable("screen.explainationstone.speaker.usb_id", ""));
        this.usbNameBox.setMaxLength(32);
        this.usbNameBox.setValue(this.usbName);
        this.addRenderableWidget(this.usbNameBox);

        this.ejectBtn = Button.builder(Component.translatable("screen.explainationstone.usb.eject"), b -> {
            if (this.hasUsb) {
                sendAction("eject", "");
            }
        }).bounds(px + 130, py + 80, 48, 16).build();
        this.addRenderableWidget(this.ejectBtn);

        this.lockToggle = new ToggleSwitch(px + 260, py + 8, this.locked, value -> {
            this.locked = value;
            refreshWidgets();
            sendApply();
        });
        this.addRenderableWidget(this.lockToggle);

        this.particleToggle = new ToggleSwitch(px + 260, py + 36, this.particles, value -> {
            this.particles = value;
            sendApply();
        });
        this.addRenderableWidget(this.particleToggle);

        this.volumeSlider = new VolumeSlider(px + 190, py + 60, 120, 20, this.range);
        this.addRenderableWidget(this.volumeSlider);

        this.playModeBtn = Button.builder(Component.empty(), b -> {
            this.playMode = cycle(PLAY_MODES, this.playMode);
            refreshWidgets();
            sendApply();
        }).bounds(px + 246, py + 86, 66, 18).build();
        this.addRenderableWidget(this.playModeBtn);

        this.prevBtn = Button.builder(Component.literal("|<"), b -> sendAction("transport", "prev"))
                .bounds(px + 196, py + 116, 34, 20).build();
        this.addRenderableWidget(this.prevBtn);
        this.pauseBtn = Button.builder(Component.empty(), b -> sendAction("transport", "toggle"))
                .bounds(px + 234, py + 116, 34, 20).build();
        this.addRenderableWidget(this.pauseBtn);
        this.nextBtn = Button.builder(Component.literal(">|"), b -> sendAction("transport", "next"))
                .bounds(px + 272, py + 116, 34, 20).build();
        this.addRenderableWidget(this.nextBtn);

        this.closeBtn = Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(px + 256, py + 172, 54, 18).build();
        this.addRenderableWidget(this.closeBtn);

        refreshWidgets();
        PacketDistributor.sendToServer(new SpeakerGuiActionPayload(this.pos, "request", ""));
    }

    private void refreshWidgets() {
        this.redstoneBtn.setMessage(Component.translatable("screen.explainationstone.mode.action."
                + this.redstoneMode));
        this.actionBtn.setMessage(Component.translatable("screen.explainationstone.mode.action."
                + this.actionMode));
        this.playModeBtn.setMessage(Component.translatable("screen.explainationstone.mode.play."
                + this.playMode));
        this.lockToggle.setOn(this.locked);
        if (this.particleToggle != null) {
            this.particleToggle.setOn(this.particles);
        }
        if (this.nameBox != null) {
            this.nameBox.setEditable(true);
        }
        if (this.usbNameBox != null) {
            this.usbNameBox.setVisible(this.hasUsb);
            this.usbNameBox.setEditable(this.hasUsb);
        }
        this.redstoneBtn.active = true;
        this.actionBtn.active = true;
        this.playModeBtn.active = true;
        this.ejectBtn.active = this.hasUsb;
        boolean hasTracks = this.hasUsb && !this.playlist.isEmpty();
        this.prevBtn.active = hasTracks;
        this.pauseBtn.active = hasTracks;
        this.nextBtn.active = hasTracks;
        if (this.particleToggle != null) {
            this.particleToggle.active = true;
        }
        if (this.volumeSlider != null) {
            this.volumeSlider.active = true;
        }
    }

    public void onState(SpeakerGuiStatePayload payload) {
        applyState(payload);
        if (this.nameBox != null) {
            if (!this.nameBox.isFocused()) {
                this.nameBox.setValue(this.name);
            }
            if (this.usbNameBox != null && !this.usbNameBox.isFocused()) {
                this.usbNameBox.setValue(this.usbName);
            }
            refreshWidgets();
        }
    }

    private void applyState(SpeakerGuiStatePayload payload) {
        this.titleKey = payload.titleKey();
        this.name = payload.name();
        this.playlist.clear();
        if (payload.tracks() != null && !payload.tracks().isEmpty()) {
            for (String part : payload.tracks().split("\n")) {
                if (!part.isBlank()) {
                    this.playlist.add(part.trim());
                }
            }
        }
        this.playMode = payload.playMode();
        this.actionMode = payload.actionMode();
        this.redstoneMode = payload.redstoneMode();
        this.range = payload.range();
        this.locked = payload.locked();
        this.particles = payload.particles();
        this.hasUsb = payload.hasUsb();
        this.usbName = UsbDriveItem.stripPrefix(payload.usbName());
        this.ownerName = payload.ownerName() == null ? "" : payload.ownerName();
        int maxScroll = Math.max(0, this.playlist.size() - visibleRows());
        if (this.scroll > maxScroll) {
            this.scroll = maxScroll;
        }
    }

    private void sendApply() {
        String usbText = this.hasUsb && this.usbNameBox != null ? this.usbNameBox.getValue().trim() : this.usbName;
        String value = this.nameBox.getValue().trim() + "\n" + this.playMode + "\n" + this.actionMode
                + "\n" + this.redstoneMode + "\n" + this.range + "\n" + this.locked + "\n" + this.particles
                + "\n" + usbText;
        sendAction("apply", value);
    }

    private void sendAction(String action, String value) {
        PacketDistributor.sendToServer(new SpeakerGuiActionPayload(this.pos, action, value));
    }

    private void sendPlaylist() {
        sendAction("playlist", String.join("\n", this.playlist));
    }

    private static String cycle(String[] values, String current) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                return values[(i + 1) % values.length];
            }
        }
        return values[0];
    }

    private boolean inList(double mx, double my) {
        int px = panelLeft();
        return mx >= px + 10 && mx <= px + 180 && my >= listTop() && my <= listTop() + listHeight();
    }

    private int rowAt(double my) {
        int row = this.scroll + (int) ((my - listTop()) / ROW_H);
        if (row < 0 || row >= this.playlist.size()) {
            return -1;
        }
        return row;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.hasUsb && inList(mouseX, mouseY)) {
            int row = rowAt(mouseY);
            if (row >= 0) {
                this.dragging = row;
                this.dragMouseY = mouseY;
                this.dragDrawY = listTop() + (row - this.scroll) * ROW_H;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging >= 0 && this.dragging < this.playlist.size()) {
            this.dragMouseY = mouseY;
            int row = rowAt(mouseY);
            if (row >= 0 && row != this.dragging) {
                String value = this.playlist.remove(this.dragging);
                this.playlist.add(row, value);
                this.dragging = row;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.dragging >= 0) {
            this.dragging = -1;
            sendPlaylist();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inList(mouseX, mouseY)) {
            int maxScroll = Math.max(0, this.playlist.size() - visibleRows());
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x80000000);
        int px = panelLeft();
        int py = panelTop();
        graphics.fill(px, py, px + PANEL_W, py + PANEL_H, COLOR_PANEL);
        drawBorder(graphics, px, py, PANEL_W, PANEL_H, COLOR_BORDER);
        // USB list box
        graphics.fill(px + 9, py + 99, px + 181, py + 190, COLOR_LIST);
        drawBorder(graphics, px + 9, py + 99, 172, 91, COLOR_BORDER);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int px = panelLeft();
        int py = panelTop();
        // Left column
        graphics.drawString(this.font, Component.translatable(this.titleKey), px + 10, py + 11, COLOR_TEXT, false);
        graphics.drawString(this.font, "#", px + 58, py + 11, COLOR_TEXT, false);
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.redstone"),
                px + 10, py + 33, COLOR_TEXT, false);
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.action"),
                px + 10, py + 57, COLOR_TEXT, false);
        // USB header
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.usb_prefix"),
                px + 12, py + 84, COLOR_TEXT, false);
        if (!this.hasUsb) {
            graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.usb_empty"),
                    px + 46, py + 84, COLOR_TEXT_DIM, false);
        }
        // playlist rows
        if (this.playlist.isEmpty()) {
            graphics.drawString(this.font,
                    Component.translatable(this.hasUsb
                            ? "screen.explainationstone.speaker.no_songs"
                            : "screen.explainationstone.speaker.usb_empty"),
                    px + 16, py + 120, COLOR_TEXT_DIM, false);
        } else {
            if (this.dragging >= 0) {
                this.dragDrawY = Mth.lerp(0.45, this.dragDrawY, this.dragMouseY);
            }
            int end = Math.min(this.playlist.size(), this.scroll + visibleRows());
            for (int i = this.scroll; i < end; i++) {
                if (i == this.dragging) {
                    continue;
                }
                int y = listTop() + (i - this.scroll) * ROW_H;
                graphics.fill(px + 12, y, px + 178, y + ROW_H - 1, COLOR_ROW);
                drawBorder(graphics, px + 12, y, 166, ROW_H - 1, COLOR_ROW_BORDER);
                String label = this.font.plainSubstrByWidth(this.playlist.get(i), 132);
                graphics.drawString(this.font, label, px + 16, y + 3, COLOR_TEXT, false);
                // drag handle bars
                int hx = px + 166;
                graphics.fill(hx, y + 3, hx + 7, y + 4, COLOR_TEXT);
                graphics.fill(hx, y + 6, hx + 7, y + 7, COLOR_TEXT);
                graphics.fill(hx, y + 9, hx + 7, y + 10, COLOR_TEXT);
            }
            // 被拖动的行跟随鼠标
            if (this.dragging >= 0 && this.dragging < this.playlist.size()) {
                int y = (int) Mth.clamp(this.dragDrawY, listTop(), listTop() + listHeight() - ROW_H);
                graphics.fill(px + 12, y - 1, px + 178, y + ROW_H, 0xFF3E8E41);
                drawBorder(graphics, px + 12, y - 1, 166, ROW_H, COLOR_BORDER);
                String label = this.font.plainSubstrByWidth(this.playlist.get(this.dragging), 132);
                graphics.drawString(this.font, label, px + 16, y + 2, COLOR_TEXT, false);
                int hx = px + 166;
                graphics.fill(hx, y + 2, hx + 7, y + 3, COLOR_TEXT);
                graphics.fill(hx, y + 5, hx + 7, y + 6, COLOR_TEXT);
                graphics.fill(hx, y + 8, hx + 7, y + 9, COLOR_TEXT);
            }
        }
        // Right column
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.lock"),
                px + 194, py + 11, COLOR_TEXT, false);
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.particles"),
                px + 194, py + 39, COLOR_TEXT, false);
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.play_mode"),
                px + 194, py + 91, COLOR_TEXT, false);
        // 播放/暂停按钮图标：播放时显示两条竖线，否则显示白色三角形；无歌曲时按钮变灰
        boolean hasTracks = this.hasUsb && !this.playlist.isEmpty();
        boolean showPause = hasTracks && ClientPlayback.isPlayingAt(this.pos) && !ClientPlayback.isPausedAt(this.pos);
        int cx = px + 251;
        int cy = py + 126;
        int icon = hasTracks ? 0xFFFFFFFF : 0xFF8C8C8C;
        if (showPause) {
            graphics.fill(cx - 4, cy - 5, cx - 1, cy + 5, icon);
            graphics.fill(cx + 1, cy - 5, cx + 4, cy + 5, icon);
        } else {
            for (int i = 0; i < 5; i++) {
                graphics.fill(cx - 4 + i, cy - 5 + i, cx - 3 + i, cy + 6 - i, icon);
            }
        }
        graphics.drawString(this.font,
                Component.translatable("screen.explainationstone.speaker.owner",
                        this.ownerName.isEmpty() ? "-" : this.ownerName),
                px + 194, py + 146, COLOR_TEXT_DIM, false);
        if (this.locked) {
            graphics.drawString(this.font, Component.translatable("screen.explainationstone.speaker.locked_hint"),
                    px + 194, py + 158, 0xFFFFA040, false);
        }
    }

    @Override
    public void onClose() {
        if (this.nameBox != null) {
            this.name = this.nameBox.getValue().trim();
        }
        sendApply();
        super.onClose();
    }

    private class VolumeSlider extends AbstractSliderButton {
        VolumeSlider(int x, int y, int width, int height, int initialRange) {
            super(x, y, width, height, Component.empty(), (Mth.clamp(initialRange, 4, 64) - 4) / 60.0);
            updateMessage();
        }

        private int currentRange() {
            return (int) Math.round(4 + this.value * 60);
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable("screen.explainationstone.speaker.volume", currentRange()));
        }

        @Override
        protected void applyValue() {
            this.setMessage(Component.translatable("screen.explainationstone.speaker.volume", currentRange()));
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            SpeakerScreen.this.range = currentRange();
            sendApply();
        }
    }

    /** 类似基岩版的双格切换按钮：一格是滑块，另一格显示开关状态。 */
    private static class ToggleSwitch extends AbstractWidget {
        private boolean on;
        private final java.util.function.Consumer<Boolean> onChange;

        ToggleSwitch(int x, int y, boolean initial, java.util.function.Consumer<Boolean> onChange) {
            super(x, y, 32, 16, Component.empty());
            this.on = initial;
            this.onChange = onChange;
        }

        void setOn(boolean value) {
            this.on = value;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.on = !this.on;
            this.onChange.accept(this.on);
        }

        private static void raised(GuiGraphics g, int x, int y, int w, int h, int base) {
            g.fill(x, y, x + w, y + h, base);
            g.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
            g.fill(x, y, x + 1, y + h, 0xFFFFFFFF);
            g.fill(x, y + h - 1, x + w, y + h, 0xFF6E6E6E);
            g.fill(x + w - 1, y, x + w, y + h, 0xFF6E6E6E);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            // outer frame
            g.fill(x, y, x + 32, y + 16, 0xFF1E1E1E);
            g.fill(x + 1, y + 1, x + 31, y + 15, 0xFF4A4A4A);
            int ly = y + 1;
            int bh = 14;
            if (!this.on) {
                // 左格：滑块；右格：关闭指示
                raised(g, x + 1, ly, 15, bh, 0xFFC6C6C6);
                g.fill(x + 17, ly, x + 31, ly + bh, 0xFF5A5A5A);
                int sx = x + 21;
                int sy = y + 5;
                g.fill(sx, sy, sx + 7, sy + 1, 0xFF333333);
                g.fill(sx, sy + 6, sx + 7, sy + 7, 0xFF333333);
                g.fill(sx, sy, sx + 1, sy + 7, 0xFF333333);
                g.fill(sx + 6, sy, sx + 7, sy + 7, 0xFF333333);
            } else {
                // 左格：绿色开启指示；右格：滑块
                g.fill(x + 1, ly, x + 16, ly + bh, 0xFF3E7D3A);
                g.fill(x + 7, y + 4, x + 9, y + 12, 0xFFF0F0F0);
                raised(g, x + 16, ly, 15, bh, 0xFFC6C6C6);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        }
    }
}
