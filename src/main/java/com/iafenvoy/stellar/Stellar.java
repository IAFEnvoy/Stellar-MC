package com.iafenvoy.stellar;

import com.iafenvoy.stellar.data.stars.StarCatalogFiles;
import com.iafenvoy.stellar.registry.StellarBackgrounds;
import com.iafenvoy.stellar.registry.StellarBodyRenderers;
import com.iafenvoy.stellar.registry.StellarItems;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Stellar.MOD_ID)
public class Stellar {
    public static final String MOD_ID = "stellar";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Stellar(IEventBus bus) {
        StarCatalogFiles.installDefaults();
        StellarBackgrounds.REGISTRY.register(bus);
        StellarBodyRenderers.REGISTRY.register(bus);
        StellarItems.REGISTRY.register(bus);
    }
}
