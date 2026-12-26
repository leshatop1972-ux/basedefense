package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.Chemistry;
import com.lesha_top1972.basedefense.chemistry.ChemistryJournalState;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.fluid.Fluid;

import java.util.ArrayList;
import java.util.List;

public final class ChemistryClient {
    private ChemistryClient() {}

    private static void registerFluid(Fluid fluid, String texture, boolean translucent) {
        FluidRenderHandlerRegistry.INSTANCE.register(fluid, new SimpleFluidRenderHandler(
                Chemistry.id("block/" + texture), Chemistry.id("block/" + texture)));
        BlockRenderLayerMap.INSTANCE.putFluid(fluid, translucent ? RenderLayer.getTranslucent() : RenderLayer.getSolid());
    }

    public static void init() {
        registerFluid(Chemistry.BIOFLUID, "hematic_still", true);
        registerFluid(Chemistry.MINERAL_WATER_FLUID, "mineral_water_still", true);
        registerFluid(Chemistry.BRINE_FLUID, "brine_still", true);
        registerFluid(Chemistry.OIL_FLUID, "crude_oil_still", false);
        ClientPlayNetworking.registerGlobalReceiver(ChemistryJournalState.SYNC, (client, handler, buf, sender) -> {
            boolean open = buf.readBoolean();
            int size = buf.readVarInt();
            if (size < 0 || size > 256) return;
            List<ChemistryJournalState.Discovery> entries = new ArrayList<>(size);
            for (int n = 0; n < size; n++) {
                String id = buf.readString();
                String researcher = buf.readString();
                long day = buf.readLong();
                boolean sampled = buf.readBoolean();
                if (Chemistry.knownSource(id)) entries.add(new ChemistryJournalState.Discovery(id, researcher, day, sampled));
            }
            List<ChemistryJournalState.Discovery> snapshot = List.copyOf(entries);
            client.execute(() -> {
                if (client.getNetworkHandler() != handler) return;
                if (client.currentScreen instanceof ChemistryJournalScreen journal) {
                    journal.update(snapshot);
                } else if (open) {
                    client.setScreen(new ChemistryJournalScreen(snapshot));
                }
            });
        });
    }
}
