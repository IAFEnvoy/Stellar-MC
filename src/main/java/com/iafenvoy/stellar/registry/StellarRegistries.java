package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

@EventBusSubscriber
public final class StellarRegistries {
    public static final Registry<MapCodec<? extends BackgroundProcessor>> BACKGROUND_PROCESSOR = new RegistryBuilder<>(StellarResourceKeys.BACKGROUND_PROCESSOR).sync(true).create();
    public static final Registry<MapCodec<? extends BodyRendererType>> BODY_RENDERER = new RegistryBuilder<>(StellarResourceKeys.BODY_RENDERER).sync(true).create();

    @SubscribeEvent
    public static void registerRegistries(NewRegistryEvent event) {
        event.register(BACKGROUND_PROCESSOR);
        event.register(BODY_RENDERER);
    }
}
