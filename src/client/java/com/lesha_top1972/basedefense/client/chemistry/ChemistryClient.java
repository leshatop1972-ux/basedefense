package com.lesha_top1972.basedefense.client.chemistry;

import com.lesha_top1972.basedefense.chemistry.Chemistry;
import com.lesha_top1972.basedefense.chemistry.ChemistryJournalState;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.minecraft.client.render.RenderLayer;

import java.util.ArrayList;
import java.util.List;

public final class ChemistryClient {
    private ChemistryClient() {}

    public static void init() {
        FluidRenderHandlerRegistry.INSTANCE.register(Chemistry.BIOFLUID, new SimpleFluidRenderHandler(
                Chemistry.id("block/hematic_still"), Chemistry.id("block/hematic_still")));
        BlockRenderLayerMap.INSTANCE.putFluid(Chemistry.BIOFLUID, RenderLayer.getTranslucent());
        ClientPlayNetworking.registerGlobalReceiver(ChemistryJournalState.SYNC, (client, handler, buf, sender) -> {
            boolean open = buf.readBoolean();
            int size = buf.readVarInt();
            if (size < 0 || size > 256) return;
            List<ChemistryJournalState.Discovery> entries = new ArrayList<>(size);
            for (int n = 0; n < size; n++) {
                String id = buf.readString();
                String researcher = buf.readString();
                long day = buf.readLong();
                if (Chemistry.knownSource(id)) entries.add(new ChemistryJournalState.Discovery(id, researcher, day));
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
