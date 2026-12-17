package com.iafenvoy.stellar.network;

import com.iafenvoy.stellar.network.payload.AtlasCloseC2SPayload;
import com.iafenvoy.stellar.network.payload.AtlasS2CPayload;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.runtime.sky.SkyServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber
public final class NetworkManager {
    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(BackgroundS2CPayload.TYPE, BackgroundS2CPayload.STREAM_CODEC)
                .playToClient(SkyS2CPayload.TYPE, SkyS2CPayload.STREAM_CODEC)
                .playToClient(AtlasS2CPayload.TYPE, AtlasS2CPayload.STREAM_CODEC)
                .playToServer(AtlasCloseC2SPayload.TYPE, AtlasCloseC2SPayload.CODEC, (p, ctx) -> SkyServer.unsubscribe(ctx.player().getUUID(), p.session()));
    }
}
