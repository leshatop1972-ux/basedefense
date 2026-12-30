package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherOptions;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.widget.OptionListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(VideoOptionsScreen.class)
public abstract class WeatherOptionsMixin {
    @Shadow private OptionListWidget list;
    @Inject(method="init",at=@At("TAIL"))
    private void basedefense$weatherOptions(CallbackInfo ci) { list.addSingleOptionEntry(WeatherOptions.option()); }
}
