package com.lesha_top1972.basedefense.client.weather;
import com.mojang.serialization.Codec;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class WeatherOptions {
    public enum Quality { VANILLA, LIGHT, NORMAL, CINEMATIC }
    public static Quality quality = Quality.NORMAL;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("basedefense-weather.txt");
    private static SimpleOption<Integer> option;
    static void init() {
        try { if (Files.isRegularFile(FILE)) quality = Quality.valueOf(Files.readString(FILE).trim()); } catch (Exception ignored) {}
    }
    public static SimpleOption<Integer> option() {
        if (option == null) option = new SimpleOption<>("options.basedefense.weather",
                SimpleOption.constantTooltip(Text.translatable("options.basedefense.weather.tooltip")),
                (label,value)->Text.translatable("options.generic_value",label,Text.translatable("options.basedefense.weather."+Quality.values()[value].name().toLowerCase(java.util.Locale.ROOT))),
                new SimpleOption.PotentialValuesBasedCallbacks<>(List.of(0,1,2,3), Codec.intRange(0,3)), quality.ordinal(),
                v->set(Quality.values()[v]));
        return option;
    }
    private static void set(Quality q) {
        quality=q;
        WeatherAudio.reset(); WeatherGeometry.reset();
        try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE,quality.name()); } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("BaseDefense Weather").warn("Could not save weather settings",e);
        }
    }
}
