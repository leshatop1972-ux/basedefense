package com.lesha_top1972.basedefense.weather;
import com.lesha_top1972.basedefense.Basedefense;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class WeatherSounds {
    public static final SoundEvent RAIN = sound("rain");
    public static final SoundEvent DOWNPOUR = sound("downpour");
    public static final SoundEvent WIND = sound("wind");
    public static final SoundEvent LEAVES = sound("leaves");
    public static final SoundEvent ROOF_WOOD = sound("roof_wood");
    public static final SoundEvent ROOF_METAL = sound("roof_metal");
    public static final SoundEvent SHELTER = sound("shelter");
    public static final SoundEvent SNOW = sound("snow");
    public static final SoundEvent BLIZZARD = sound("blizzard");
    public static final SoundEvent SNOW_DRIFT = sound("snow_drift");
    public static final SoundEvent SNOW_SHELTER = sound("snow_shelter");
    public static final SoundEvent THUNDER = sound("thunder");
    public static final SoundEvent THUNDER_DISTANT = sound("thunder_distant");
    private static SoundEvent sound(String name) {
        Identifier id = new Identifier(Basedefense.MOD_ID, "weather." + name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }
    public static void init() {}
}
