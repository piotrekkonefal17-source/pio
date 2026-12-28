package com.hollow.client;

import com.hollow.HollowMod;
import com.hollow.Meadow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public class MeadowMusic extends AbstractTickableSoundInstance {
    private static MeadowMusic current;

    private MeadowMusic() {
        super(HollowMod.MEADOW_MUSIC.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        looping = true;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
    }

    private static boolean there() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Meadow.KEY;
    }

    @Override
    public void tick() {
        if (!there()) stop();
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> {
            var sounds = Minecraft.getInstance().getSoundManager();
            if (there() && (current == null || !sounds.isActive(current))) {
                current = new MeadowMusic();
                sounds.play(current);
            }
        });
    }
}
