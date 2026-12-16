package com.iafenvoy.stellar.network;

import com.iafenvoy.stellar.network.payload.AtlasS2CPayload;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.runtime.TelescopeState;
import com.iafenvoy.stellar.screen.AtlasScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(Dist.CLIENT)
public final class ClientNetworkManager {
    @SubscribeEvent
    public static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(SkyS2CPayload.TYPE, (packet, ctx) -> TelescopeState.receiveSky(packet));
        event.register(AtlasS2CPayload.TYPE, (packet, ctx) -> AtlasScreen.receive(packet));
        event.register(BackgroundS2CPayload.TYPE, (packet, ctx) -> TelescopeState.backdrop = packet);
    }
}
