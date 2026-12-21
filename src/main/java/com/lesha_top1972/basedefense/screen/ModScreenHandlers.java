package com.lesha_top1972.basedefense.screen;

import com.lesha_top1972.basedefense.Basedefense;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;

/** Все типы меню мода. */
public final class ModScreenHandlers {

    /** Меню стола амулетов (два амулета + пустой кулон → новый амулет). */
    public static final ScreenHandlerType<AmuletTableScreenHandler> AMULET_TABLE = Registry.register(
            Registries.SCREEN_HANDLER,
            new Identifier(Basedefense.MOD_ID, "amulet_table"),
            new ScreenHandlerType<>(AmuletTableScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

    /** Меню рюкзака (2 или 3 ряда). Клиенту передаются ряды и хозяин рюкзака. */
    public static final ScreenHandlerType<com.lesha_top1972.basedefense.clothing.BackpackScreenHandler> BACKPACK =
            Registry.register(Registries.SCREEN_HANDLER, new Identifier(Basedefense.MOD_ID, "backpack"),
                    new ExtendedScreenHandlerType<>(com.lesha_top1972.basedefense.clothing.BackpackScreenHandler::new));

    private ModScreenHandlers() {
    }

    public static void init() {
        // Пустой метод: вызов нужен, чтобы класс загрузился и меню зарегистрировалось.
    }
}
