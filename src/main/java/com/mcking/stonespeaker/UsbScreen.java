package com.mcking.stonespeaker;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.mcking.stonespeaker.client.ClientSoundPack;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** U 盘界面：USB 编号、歌单勾选与拖动排序、打开文件夹、弹出。 */
public class UsbScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int PANEL_H = 212;
    private static final int ROW_H = 16;
    private static final int HANDLE_W = 18;

    private static final int COLOR_PANEL = 0xFF3B3B42;
    private static final int COLOR_BORDER = 0xFF15151A;
    private static final int COLOR_LIST = 0xFF26262C;
    private static final int COLOR_ROW = 0xFF474750;
    private static final int COLOR_ROW_BORDER = 0xFF1A1A20;
    private static final int COLOR_TEXT = 0xFFEDEDED;
    private static final int COLOR_TEXT_DIM = 0xFFB0B0B0;

    private final ItemStack stack;
    private final List<String> rows = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private EditBox nameBox;
    private String name;
    private int scroll;
    private int dragging = -1;
    private double dragMouseY;
    private double dragDrawY;

    public UsbScreen(ItemStack stack) {
        super(Component.translatable("screen.explainationstone.usb"));
        this.stack = stack;
        Component custom = stack.get(DataComponents.CUSTOM_NAME);
        this.name = custom != null ? UsbDriveItem.stripPrefix(custom.getString()) : "";
        List<String> playlist = ModComponents.getPlaylist(stack);
        this.selected.addAll(playlist);
        List<String> available = new ArrayList<>(UsbLibrary.listTracks());
        for (String track : playlist) {
            if (available.contains(track)) {
                this.rows.add(track);
            }
        }
        for (String track : available) {
            if (!this.rows.contains(track)) {
                this.rows.add(track);
            }
        }
    }

    private int panelLeft() {
        return (this.width - PANEL_W) / 2;
    }

    private int panelTop() {
        return (this.height - PANEL_H) / 2;
    }

    private int listTop() {
        return panelTop() + 32;
    }

    private int listHeight() {
        return 132;
    }

    private int visibleRows() {
        return listHeight() / ROW_H;
    }

    @Override
    protected void init() {
        int px = panelLeft();
        int py = panelTop();
        this.nameBox = new EditBox(this.font, px + 42, py + 6, 140, 16,
                Component.translatable("screen.explainationstone.usb.name"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setValue(this.name);
        this.addRenderableWidget(this.nameBox);
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.explainationstone.usb.folder"),
                button -> Util.getPlatform().openFile(UsbLibrary.musicDir().toFile()))
                .bounds(px + 18, py + 178, 110, 20).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.explainationstone.usb.eject"), button -> this.onClose())
                .bounds(px + 134, py + 178, 108, 20).build());
    }

    private List<String> playlist() {
        List<String> out = new ArrayList<>();
        for (String track : this.rows) {
            if (this.selected.contains(track)) {
                out.add(track);
            }
        }
        return out;
    }

    private boolean inList(double mx, double my) {
        int px = panelLeft();
        return mx >= px + 9 && mx <= px + PANEL_W - 9 && my >= listTop() && my <= listTop() + listHeight();
    }

    private int rowAt(double my) {
        int row = this.scroll + (int) ((my - listTop()) / ROW_H);
        if (row < 0 || row >= this.rows.size()) {
            return -1;
        }
        return row;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inList(mouseX, mouseY)) {
            int row = rowAt(mouseY);
            if (row >= 0) {
                int px = panelLeft();
                boolean handle = mouseX >= px + PANEL_W - 10 - HANDLE_W;
                if (handle) {
                    this.dragging = row;
                    this.dragMouseY = mouseY;
                    this.dragDrawY = listTop() + (row - this.scroll) * ROW_H;
                } else {
                    String track = this.rows.get(row);
                    if (!this.selected.remove(track)) {
                        this.selected.add(track);
                    }
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging >= 0 && this.dragging < this.rows.size()) {
            this.dragMouseY = mouseY;
            int row = rowAt(mouseY);
            if (row >= 0 && row != this.dragging) {
                String value = this.rows.remove(this.dragging);
                this.rows.add(row, value);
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
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inList(mouseX, mouseY)) {
            int maxScroll = Math.max(0, this.rows.size() - visibleRows());
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(scrollY), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x80000000);
        int px = panelLeft();
        int py = panelTop();
        graphics.fill(px, py, px + PANEL_W, py + PANEL_H, COLOR_PANEL);
        drawBorder(graphics, px, py, PANEL_W, PANEL_H, COLOR_BORDER);
        graphics.fill(px + 9, py + 31, px + PANEL_W - 9, py + 165, COLOR_LIST);
        drawBorder(graphics, px + 9, py + 31, PANEL_W - 18, 134, COLOR_BORDER);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int px = panelLeft();
        int py = panelTop();
        graphics.drawString(this.font, Component.translatable("screen.explainationstone.usb_prefix"),
                px + 10, py + 10, COLOR_TEXT, false);
        if (this.nameBox != null && this.nameBox.getValue().isEmpty() && !this.nameBox.isFocused()) {
            graphics.drawString(this.font, Component.translatable("screen.explainationstone.usb.name"),
                    px + 47, py + 10, COLOR_TEXT_DIM, true);
        }
        if (this.rows.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.explainationstone.usb.empty"),
                    px + 14, py + 36, COLOR_TEXT_DIM, false);
            return;
        }
        int end = Math.min(this.rows.size(), this.scroll + visibleRows());
        if (this.dragging >= 0) {
            this.dragDrawY = Mth.lerp(0.45, this.dragDrawY, this.dragMouseY);
        }
        for (int i = this.scroll; i < end; i++) {
            if (i == this.dragging) {
                continue;
            }
            int y = listTop() + (i - this.scroll) * ROW_H;
            String track = this.rows.get(i);
            boolean sel = this.selected.contains(track);
            graphics.fill(px + 12, y, px + PANEL_W - 12, y + ROW_H - 1, COLOR_ROW);
            drawBorder(graphics, px + 12, y, PANEL_W - 24, ROW_H - 1, COLOR_ROW_BORDER);
            // 选中 = 把原本打勾的小方块整格涂绿
            int bx = px + 16;
            int by = y + 4;
            graphics.fill(bx, by, bx + 8, by + 8, sel ? 0xFF3E8E41 : 0xFFB0B0B0);
            drawBorder(graphics, bx, by, 8, 8, 0xFF101014);
            String label = this.font.plainSubstrByWidth(track, PANEL_W - 60);
            graphics.drawString(this.font, label, bx + 12, y + 4, COLOR_TEXT, false);
            int hx = px + PANEL_W - 24;
            graphics.fill(hx, y + 4, hx + 8, y + 5, COLOR_TEXT);
            graphics.fill(hx, y + 7, hx + 8, y + 8, COLOR_TEXT);
            graphics.fill(hx, y + 10, hx + 8, y + 11, COLOR_TEXT);
        }
        // 被拖动的曲目跟随鼠标
        if (this.dragging >= 0 && this.dragging < this.rows.size()) {
            int y = (int) Mth.clamp(this.dragDrawY, listTop(), listTop() + listHeight() - ROW_H);
            String track = this.rows.get(this.dragging);
            boolean sel = this.selected.contains(track);
            graphics.fill(px + 12, y - 1, px + PANEL_W - 12, y + ROW_H, 0xFF5A5A66);
            drawBorder(graphics, px + 12, y - 1, PANEL_W - 24, ROW_H, 0xFF101014);
            int bx = px + 16;
            int by = y + 3;
            graphics.fill(bx, by, bx + 8, by + 8, sel ? 0xFF3E8E41 : 0xFFB0B0B0);
            drawBorder(graphics, bx, by, 8, 8, 0xFF101014);
            String label = this.font.plainSubstrByWidth(track, PANEL_W - 60);
            graphics.drawString(this.font, label, bx + 12, y + 3, 0xFFFFFFFF, false);
            int hx = px + PANEL_W - 24;
            graphics.fill(hx, y + 3, hx + 8, y + 4, 0xFFFFFFFF);
            graphics.fill(hx, y + 6, hx + 8, y + 7, 0xFFFFFFFF);
            graphics.fill(hx, y + 9, hx + 8, y + 10, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        String name = this.nameBox != null ? this.nameBox.getValue().trim() : this.name;
        PacketDistributor.sendToServer(new SetPlaylistPayload(String.join("\n", playlist()), name));
        super.onClose();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.execute(ClientSoundPack::syncAndReloadIfChanged);
        }
    }
}
