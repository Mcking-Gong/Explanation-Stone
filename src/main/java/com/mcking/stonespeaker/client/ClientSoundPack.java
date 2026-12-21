package com.mcking.stonespeaker.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcking.stonespeaker.StoneSpeaker;
import com.mcking.stonespeaker.UsbLibrary;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * 把 config 曲库挂成运行时资源包：music 目录里的 track_i.ogg 以 OGG 流的形式
 * 交给 Minecraft 自带的声音引擎播放（和唱片机走同一套 OpenAL 管线）。
 */
public final class ClientSoundPack {
    public static final String PACK_ID = "explainationstone_music";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile List<String> packTracks = List.of();

    private ClientSoundPack() {
    }

    public static Path packDir() {
        return FMLPaths.CONFIGDIR.get().resolve(StoneSpeaker.MODID).resolve("soundpack");
    }

    private static Path importedDir() {
        return packDir().resolve("assets").resolve(StoneSpeaker.MODID).resolve("sounds").resolve("imported");
    }

    private static Path importedPath(int index) {
        return importedDir().resolve("track_" + index + ".ogg");
    }

    /** 扫描曲库并同步运行时音效包；返回是否发生了变化（变化后需要重载资源）。 */
    public static synchronized boolean syncPack() {
        UsbLibrary.ensureDefaultTrack();
        List<String> tracks = UsbLibrary.listTracks();
        Path dir = packDir();
        Path indexFile = dir.resolve("index.json");
        JsonArray previous = readIndex(indexFile);
        boolean changed = previous == null || previous.size() != tracks.size()
                || !Files.exists(dir.resolve("pack.mcmeta"));
        if (!changed) {
            for (int i = 0; i < tracks.size(); i++) {
                String name = tracks.get(i);
                Path src = UsbLibrary.trackPath(name);
                Path dst = importedPath(i);
                try {
                    JsonObject rec = previous.get(i).getAsJsonObject();
                    if (!rec.get("name").getAsString().equals(name)
                            || rec.get("size").getAsLong() != Files.size(src)
                            || rec.get("mtime").getAsLong() != Files.getLastModifiedTime(src).toMillis()
                            || !Files.exists(dst)) {
                        changed = true;
                        break;
                    }
                } catch (Throwable t) {
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            writePack(tracks);
        }
        packTracks = List.copyOf(tracks);
        return changed;
    }

    private static void writePack(List<String> tracks) {
        Path dir = packDir();
        Path imported = importedDir();
        try {
            Files.createDirectories(imported);
            JsonObject meta = new JsonObject();
            JsonObject pack = new JsonObject();
            pack.addProperty("pack_format", 34);
            pack.addProperty("description", "Explanation Stone music");
            meta.add("pack", pack);
            try (Writer writer = Files.newBufferedWriter(dir.resolve("pack.mcmeta"), StandardCharsets.UTF_8)) {
                GSON.toJson(meta, writer);
            }
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(imported, "track_*.ogg")) {
                for (Path stale : stream) {
                    Files.deleteIfExists(stale);
                }
            }
            JsonArray index = new JsonArray();
            for (int i = 0; i < tracks.size(); i++) {
                String name = tracks.get(i);
                Path src = UsbLibrary.trackPath(name);
                Path dst = importedPath(i);
                try {
                    Files.deleteIfExists(dst);
                    try {
                        Files.createLink(dst, src);
                    } catch (Throwable linkFailed) {
                        Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
                    }
                    JsonObject rec = new JsonObject();
                    rec.addProperty("name", name);
                    rec.addProperty("size", Files.size(src));
                    rec.addProperty("mtime", Files.getLastModifiedTime(src).toMillis());
                    index.add(rec);
                } catch (IOException ignored) {
                }
            }
            try (Writer writer = Files.newBufferedWriter(dir.resolve("index.json"), StandardCharsets.UTF_8)) {
                GSON.toJson(index, writer);
            }
        } catch (IOException ignored) {
        }
    }

    private static JsonArray readIndex(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            return element.isJsonArray() ? element.getAsJsonArray() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 当前音效包里曲目顺序；返回的是曲库排序后的列表。 */
    public static List<String> tracks() {
        List<String> snapshot = packTracks;
        if (snapshot.isEmpty()) {
            syncPack();
            snapshot = packTracks;
        }
        return snapshot;
    }

    /** 曲目名对应的资源槽位，找不到返回 -1。 */
    public static int slotOf(String trackName) {
        return tracks().indexOf(trackName);
    }

    /** 注册到 AddPackFindersEvent：把运行时音效包作为必需资源包加入。 */
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        event.addRepositorySource(consumer -> {
            syncPack();
            Path dir = packDir();
            if (!Files.isDirectory(dir)) {
                return;
            }
            PackLocationInfo info = new PackLocationInfo(PACK_ID,
                    Component.translatable("pack.explainationstone.music"), PackSource.BUILT_IN,
                    Optional.empty());
            Pack.ResourcesSupplier supplier = BuiltInPackSource.fromName(location ->
                    new PathPackResources(location, dir));
            Pack pack = Pack.readMetaAndCreate(info, supplier, PackType.CLIENT_RESOURCES,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }

    /** 曲库有变化时重建音效包并触发资源重载。 */
    public static void syncAndReloadIfChanged() {
        if (syncPack()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null) {
                minecraft.reloadResourcePacks();
            }
        }
    }
}
