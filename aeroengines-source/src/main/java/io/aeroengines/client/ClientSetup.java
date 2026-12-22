package io.aeroengines.client;

import io.aeroengines.AeroEngines;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class ClientSetup {
    public static void register(IEventBus bus) {
        bus.addListener((ModelEvent.RegisterAdditional e) -> {
            for (String name : new String[]{"flange", "spinner", "radial_cyl", "large_cyl", "rotary_cyl", "rotary_core"})
                e.register(part(name));
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(AeroEngines.ENGINE_BE.get(), EngineRenderer::new);
            e.registerBlockEntityRenderer(AeroEngines.CONNECTOR_BE.get(), HoseRenderer::new);
        });
    }

    static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(AeroEngines.id("part/" + name));
    }
}
