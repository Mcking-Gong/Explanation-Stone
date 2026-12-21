package com.mcking.stonespeaker.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import com.mcking.stonespeaker.PlaylistCommandPayload;
import com.mcking.stonespeaker.StoneSpeaker;
import com.mcking.stonespeaker.UsbLibrary;

import com.mojang.blaze3d.audio.Channel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.sounds.SoundSource;

/**
 * 客户端播放：声音交给 Minecraft 自己的声音引擎（唱片机同款 OpenAL 管线），
 * 位置在方块中心、LINEAR 衰减，音量 = 传播距离 / 16。
 * 这样 Sable（Create: Aeronautics）的音效 mixin 会自动把物理结构上的声音
 * 转换到世界坐标并跟随结构移动。
 */
public final class ClientPlayback {
    private static final Map<BlockPos, Config> CONFIGS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Playing> PLAYING = new ConcurrentHashMap<>();
    private static final Random RANDOM = new Random();
    private static final int ATTENUATION_DISTANCE = 16;

    private ClientPlayback() {
    }

    public static boolean isPlayingAt(BlockPos pos) {
        Playing playing = PLAYING.get(pos);
        return playing != null && !playing.closed;
    }

    public static boolean isPausedAt(BlockPos pos) {
        Playing playing = PLAYING.get(pos);
        return playing != null && playing.paused;
    }

    public record Config(List<String> tracks, String playMode, int range, boolean particles) {
    }

    public static void sync(BlockPos pos, String rawTracks, String playMode, int range, boolean particles) {
        BlockPos key = pos.immutable();
        Config config = new Config(parseTracks(rawTracks), playMode, Math.max(4, range), particles);
        CONFIGS.put(key, config);
        Playing playing = PLAYING.get(key);
        if (playing != null) {
            playing.updateConfig(config);
        }
    }

    public static void command(BlockPos pos, int command) {
        BlockPos key = pos.immutable();
        switch (command) {
            case PlaylistCommandPayload.PLAY -> {
                Config config = CONFIGS.get(key);
                if (config == null || config.tracks().isEmpty()) {
                    return;
                }
                Playing playing = PLAYING.get(key);
                if (playing == null) {
                    playing = new Playing(key, config);
                    PLAYING.put(key, playing);
                }
                playing.play();
            }
            case PlaylistCommandPayload.STOP -> {
                Playing playing = PLAYING.remove(key);
                if (playing != null) {
                    playing.close();
                }
            }
            case PlaylistCommandPayload.TOGGLE_PAUSE -> {
                Playing playing = PLAYING.get(key);
                if (playing != null) {
                    playing.togglePause();
                }
            }
            case PlaylistCommandPayload.NEXT -> {
                Playing playing = PLAYING.get(key);
                if (playing == null) {
                    Config config = CONFIGS.get(key);
                    if (config != null && !config.tracks().isEmpty()) {
                        playing = new Playing(key, config);
                        PLAYING.put(key, playing);
                        playing.startIndex(0);
                    }
                } else {
                    playing.next();
                }
            }
            case PlaylistCommandPayload.PREV -> {
                Playing playing = PLAYING.get(key);
                if (playing == null) {
                    Config config = CONFIGS.get(key);
                    if (config != null && !config.tracks().isEmpty()) {
                        playing = new Playing(key, config);
                        PLAYING.put(key, playing);
                        playing.startIndex(config.tracks().size() - 1);
                    }
                } else {
                    playing.prev();
                }
            }
            default -> {
            }
        }
    }

    public static void tick() {
        boolean gamePaused = Minecraft.getInstance().isPaused();
        for (Map.Entry<BlockPos, Playing> entry : List.copyOf(PLAYING.entrySet())) {
            entry.getValue().tick(gamePaused);
        }
    }

    public static void stopAll() {
        for (Playing playing : List.copyOf(PLAYING.values())) {
            playing.close();
        }
        PLAYING.clear();
    }

    private static List<String> parseTracks(String raw) {
        List<String> tracks = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String part : raw.split("\n")) {
                if (!part.isBlank()) {
                    tracks.add(part.trim());
                }
            }
        }
        return tracks;
    }

    private static SoundEngine soundEngine() {
        try {
            Field soundManagerEngine = SoundManagerFieldHolder.ENGINE;
            if (soundManagerEngine == null) {
                return null;
            }
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) {
                return null;
            }
            return (SoundEngine) soundManagerEngine.get(minecraft.getSoundManager());
        } catch (Throwable t) {
            return null;
        }
    }

    private static final class SoundManagerFieldHolder {
        static final Field ENGINE;
        static final Field INSTANCE_TO_CHANNEL;

        static {
            Field engine = null;
            Field map = null;
            try {
                engine = Class.forName("net.minecraft.client.sounds.SoundManager")
                        .getDeclaredField("soundEngine");
                engine.setAccessible(true);
                map = SoundEngine.class.getDeclaredField("instanceToChannel");
                map.setAccessible(true);
            } catch (Throwable ignored) {
            }
            ENGINE = engine;
            INSTANCE_TO_CHANNEL = map;
        }
    }

    /** Sable 会把播放实例包一层 MovingSoundInstanceDelegate，映射表的 key 是那层 delegate。 */
    private static Object channelKey(SoundInstance instance) {
        try {
            Method getDelegate = instance.getClass().getMethod("getDelegate");
            Object delegate = getDelegate.invoke(instance);
            if (delegate != null) {
                return delegate;
            }
        } catch (Throwable ignored) {
        }
        return instance;
    }

    private static ChannelAccess.ChannelHandle findHandle(SoundInstance instance) {
        try {
            SoundEngine engine = soundEngine();
            Field mapField = SoundManagerFieldHolder.INSTANCE_TO_CHANNEL;
            if (engine == null || mapField == null) {
                return null;
            }
            Map<?, ?> map = (Map<?, ?>) mapField.get(engine);
            Object handle = map.get(channelKey(instance));
            if (handle == null) {
                handle = map.get(instance);
            }
            if (handle instanceof ChannelAccess.ChannelHandle channelHandle) {
                return channelHandle;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static final class Playing {
        private final BlockPos pos;
        private List<String> tracks;
        private String playMode;
        private int range;
        private boolean particles;
        private int index;
        private TrackSoundInstance instance;
        private double elapsed;
        private double duration;
        private boolean paused;
        private boolean fallbackPaused;
        private boolean closed;
        private final Random particleRandom = new Random();
        private int particleTimer;

        private Playing(BlockPos pos, Config config) {
            this.pos = pos;
            this.tracks = config.tracks();
            this.playMode = config.playMode();
            this.range = config.range();
            this.particles = config.particles();
        }

        private float volume() {
            return Math.max(0.0625F, this.range / (float) ATTENUATION_DISTANCE);
        }

        private void updateConfig(Config config) {
            int oldRange = this.range;
            this.tracks = config.tracks();
            this.playMode = config.playMode();
            this.range = config.range();
            this.particles = config.particles();
            if (this.index >= this.tracks.size()) {
                this.index = 0;
            }
            if (this.instance != null) {
                this.instance.setTrackVolume(volume());
                if (oldRange != this.range) {
                    ChannelAccess.ChannelHandle handle = findHandle(this.instance);
                    if (handle != null) {
                        float distance = volume() * ATTENUATION_DISTANCE;
                        handle.execute(channel -> channel.linearAttenuation(distance));
                    }
                }
            }
        }

        private void play() {
            if (this.closed || this.tracks.isEmpty()) {
                return;
            }
            if (this.instance != null) {
                if (this.paused) {
                    resume();
                }
                return;
            }
            this.index = Math.min(this.index, this.tracks.size() - 1);
            startIndex(this.index);
        }

        private void togglePause() {
            if (this.instance == null) {
                play();
                return;
            }
            if (this.paused) {
                resume();
            } else {
                pause();
            }
        }

        private void pause() {
            ChannelAccess.ChannelHandle handle = findHandle(this.instance);
            if (handle != null) {
                handle.execute(Channel::pause);
                this.paused = true;
                this.fallbackPaused = false;
            } else {
                // 没有拿到通道：降级为停止，继续时从当前曲目开头重播
                stopSound();
                this.paused = true;
                this.fallbackPaused = true;
            }
        }

        private void resume() {
            if (this.fallbackPaused || this.instance == null) {
                this.paused = false;
                this.fallbackPaused = false;
                startIndex(this.index);
                return;
            }
            ChannelAccess.ChannelHandle handle = findHandle(this.instance);
            if (handle != null) {
                handle.execute(Channel::unpause);
                this.paused = false;
            } else {
                this.paused = false;
                startIndex(this.index);
            }
        }

        private void next() {
            if (this.tracks.isEmpty()) {
                return;
            }
            startIndex(nextIndex());
        }

        private void prev() {
            if (this.tracks.isEmpty()) {
                return;
            }
            startIndex(prevIndex());
        }

        private int prevIndex() {
            if (this.tracks.size() <= 1) {
                return 0;
            }
            if ("shuffle".equals(this.playMode)) {
                int candidate = RANDOM.nextInt(this.tracks.size() - 1);
                return candidate >= this.index ? candidate + 1 : candidate;
            }
            return (this.index - 1 + this.tracks.size()) % this.tracks.size();
        }

        private void onEnd() {
            if ("single".equals(this.playMode)) {
                startIndex(this.index);
            } else {
                startIndex(nextIndex());
            }
        }

        private int nextIndex() {
            if (this.tracks.size() <= 1) {
                return 0;
            }
            if ("shuffle".equals(this.playMode)) {
                int candidate = RANDOM.nextInt(this.tracks.size() - 1);
                return candidate >= this.index ? candidate + 1 : candidate;
            }
            return (this.index + 1) % this.tracks.size();
        }

        private void startIndex(int newIndex) {
            if (this.closed || this.tracks.isEmpty()) {
                return;
            }
            this.index = Math.max(0, Math.min(newIndex, this.tracks.size() - 1));
            stopSound();
            this.paused = false;
            this.fallbackPaused = false;
            int attempts = this.tracks.size();
            while (attempts-- > 0) {
                String name = this.tracks.get(this.index);
                int slot = ClientSoundPack.slotOf(name);
                if (slot < 0) {
                    this.index = nextIndex();
                    continue;
                }
                ResourceLocation location = ResourceLocation.fromNamespaceAndPath(StoneSpeaker.MODID,
                        "imported/track_" + slot);
                Sound sound = new Sound(location, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1,
                        Sound.Type.FILE, true, false, ATTENUATION_DISTANCE);
                TrackSoundInstance newInstance = new TrackSoundInstance(location, sound, this.pos,
                        volume());
                this.instance = newInstance;
                double seconds = OggDuration.seconds(UsbLibrary.trackPath(name));
                this.duration = seconds > 0 ? seconds : 180.0;
                this.elapsed = 0.0;
                try {
                    Minecraft.getInstance().getSoundManager().play(newInstance);
                } catch (Throwable t) {
                    System.out.println("[ES] sound play failed " + name + " : " + t);
                }
                return;
            }
        }

        private void tick(boolean gamePaused) {
            if (this.closed || this.instance == null || this.paused || gamePaused) {
                return;
            }
            this.elapsed += 0.05;
            if (this.particles) {
                this.particleTimer++;
                if (this.particleTimer >= 8) {
                    this.particleTimer = 0;
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.level != null) {
                        double x = this.pos.getX() + 0.5 + (this.particleRandom.nextDouble() - 0.5) * 0.7;
                        double y = this.pos.getY() + 1.05 + (this.particleRandom.nextDouble() - 0.5) * 0.2;
                        double z = this.pos.getZ() + 0.5 + (this.particleRandom.nextDouble() - 0.5) * 0.7;
                        minecraft.level.addParticle(ParticleTypes.NOTE, x, y, z,
                                this.particleRandom.nextDouble(), 0.0, 0.0);
                    }
                }
            }
            if (this.elapsed >= this.duration) {
                onEnd();
            }
        }

        private void stopSound() {
            TrackSoundInstance current = this.instance;
            this.instance = null;
            if (current != null) {
                current.markStopped();
                // Sable 包装后的声音无法通过 SoundManager.stop(instance) 直接找到，这里按通道强制停止
                ChannelAccess.ChannelHandle handle = findHandle(current);
                if (handle != null) {
                    try {
                        handle.execute(Channel::stop);
                    } catch (Throwable ignored) {
                    }
                }
                try {
                    Minecraft.getInstance().getSoundManager().stop(current);
                } catch (Throwable ignored) {
                }
            }
        }

        private void close() {
            this.closed = true;
            stopSound();
        }
    }
}
