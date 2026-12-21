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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** U 盘界面：勾选歌单 + 拖动排序，只有歌单、打开文件夹、弹出。 */
public class UsbScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int PANEL_H = 200;
    private static final int ROW_H = 16;
    private static final int HANDLE_W = 18;

    private final ItemStack stack;
    private final List<String> rows = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private int scroll;
    private int dragging = -1;

    public UsbScreen(ItemStack stack) {
        super(Component.translatable("screen.explainationstone.usb"));
        this.stack = stack;
        List<String> playlist = ModComponents.getPlaylist(stack);
        this.selected.addAll(playlist);
        List<String> available = new ArrayList<>(UsbLibrary.listTracks());
        // 已选曲目按歌单顺序排在前面，其余按名称排序
        for (String name : playlist) {
            if (available.contains(name)) {
                this.rows.add(name);
            }
        }
        for (String name : available) {
            if (!this.rows.contains(name)) {
                this.rows.add(name);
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
        return panelTop() + 28;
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
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.explainationstone.usb.folder"),
                button -> Util.getPlatform().openFile(UsbLibrary.musicDir().toFile()))
                .bounds(px + 18, py + 168, 110, 20).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.explainationstone.usb.eject"), button -> this.onClose())
                .bounds(px + 134, py + 168, 108, 20).build());
    }

    private List<String> playlist() {
        List<String> out = new ArrayList<>();
        for (String name : this.rows) {
            if (this.selected.contains(name)) {
                out.add(name);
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
                boolean handle = mouseX >= px + PANEL_W - 9 - HANDLE_W;
                if (handle) {
                    this.dragging = row;
                } else {
                    String name = this.rows.get(row);
                    if (!this.selected.remove(name)) {
                        this.selected.add(name);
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

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        int px = panelLeft();
        int py = panelTop();
        graphics.fill(px, py, px + PANEL_W, py + PANEL_H, 0xFF9C9C9C);
        graphics.fill(px, py, px + PANEL_W, py + 1, 0xFF3C3C3C);
        graphics.fill(px, py + PANEL_H - 1, px + PANEL_W, py + PANEL_H, 0xFF3C3C3C);
        graphics.fill(px, py, px + 1, py + PANEL_H, 0xFF3C3C3C);
        graphics.fill(px + PANEL_W - 1, py, px + PANEL_W, py + PANEL_H, 0xFF3C3C3C);
        graphics.fill(px + 9, py + 27, px + PANEL_W - 9, py + 161, 0xFFB4B4B4);
        graphics.fill(px + 9, py + 27, px + PANEL_W - 9, py + 28, 0xFF4A4A4A);
        graphics.fill(px + 9, py + 160, px + PANEL_W - 9, py + 161, 0xFF4A4A4A);
        graphics.fill(px + 9, py + 27, px + 10, py + 161, 0xFF4A4A4A);
        graphics.fill(px + PANEL_W - 10, py + 27, px + PANEL_W - 9, py + 161, 0xFF4A4A4A);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int px = panelLeft();
        int py = panelTop();
        graphics.drawString(this.font, this.title, px + 10, py + 9, 0xFFFFFF);
        if (this.rows.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("screen.explainationstone.usb.empty"),
                    px + 16, py + 40, 0xFF7A2020);
            return;
        }
        int end = Math.min(this.rows.size(), this.scroll + visibleRows());
        for (int i = this.scroll; i < end; i++) {
            int y = listTop() + (i - this.scroll) * ROW_H;
            String name = this.rows.get(i);
            boolean sel = this.selected.contains(name);
            // checkbox
            int bx = px + 14;
            int by = y + 4;
            graphics.fill(bx, by, bx + 8, by + 8, 0xFFF0F0F0);
            graphics.fill(bx, by, bx + 8, by + 1, 0xFF404040);
            graphics.fill(bx, by + 7, bx + 8, by + 8, 0xFF404040);
            graphics.fill(bx, by, bx + 1, by + 8, 0xFF404040);
            graphics.fill(bx + 7, by, bx + 8, by + 8, 0xFF404040);
            if (sel) {
                graphics.fill(bx + 2, by + 3, bx + 4, by + 5, 0xFF208020);
                graphics.fill(bx + 4, by + 2, bx + 6, by + 4, 0xFF208020);
            }
            String label = this.font.plainSubstrByWidth(name, PANEL_W - 60);
            graphics.drawString(this.font, label, bx + 12, y + 4, 0xFF101010);
            // drag handle
            int hx = px + PANEL_W - 22;
            graphics.fill(hx, y + 4, hx + 8, y + 5, 0xFF303030);
            graphics.fill(hx, y + 7, hx + 8, y + 8, 0xFF303030);
            graphics.fill(hx, y + 10, hx + 8, y + 11, 0xFF303030);
        }
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new SetPlaylistPayload(String.join("\n", playlist())));
        super.onClose();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.execute(ClientSoundPack::syncAndReloadIfChanged);
        }
    }
}
