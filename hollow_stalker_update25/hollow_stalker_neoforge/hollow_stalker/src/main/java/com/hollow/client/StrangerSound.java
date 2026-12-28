package com.hollow.client;

import com.hollow.HollowMod;
import com.hollow.StrangerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public class StrangerSound extends AbstractTickableSoundInstance {
    private static StrangerSound current;

    private StrangerSound() {
        super(HollowMod.STRANGER_SOUND.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
        looping = true;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0.45F;                        // a little quiet
    }

    private static boolean chasing() {
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof StrangerEntity stranger && stranger.chasing()) return true;
        }
        return false;
    }

    @Override
    public void tick() {
        if (!chasing()) stop();
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> {
            var sounds = Minecraft.getInstance().getSoundManager();
            if (chasing() && (current == null || !sounds.isActive(current))) {
                current = new StrangerSound();
                sounds.play(current);
            }
        });
    }
}
