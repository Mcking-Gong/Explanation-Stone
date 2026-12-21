package com.mcking.stonespeaker.client;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/**
 * 和唱片机同样机制的 3D 音源：位置在方块处，使用 LINEAR 衰减，
 * 音量（同时也是可听距离）由「传播距离 / 16」决定。
 */
public final class TrackSoundInstance extends AbstractSoundInstance implements TickableSoundInstance {
    private final Sound trackSound;
    private boolean stopped;

    public TrackSoundInstance(ResourceLocation location, Sound trackSound, BlockPos pos, float volume) {
        super(location, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.trackSound = trackSound;
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
        this.volume = volume;
        this.pitch = 1.0F;
        this.looping = false;
        this.delay = 0;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.relative = false;
    }

    public void setTrackVolume(float value) {
        this.volume = value;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        WeighedSoundEvents events = new WeighedSoundEvents(this.location, null);
        events.addSound(this.trackSound);
        this.sound = this.trackSound;
        return events;
    }

    @Override
    public boolean isStopped() {
        return this.stopped;
    }

    public void markStopped() {
        this.stopped = true;
    }

    @Override
    public void tick() {
    }
}
