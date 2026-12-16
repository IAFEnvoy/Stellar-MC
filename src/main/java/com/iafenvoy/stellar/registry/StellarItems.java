package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.Stellar;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NonNull;

@EventBusSubscriber
public final class StellarItems {
    public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(Stellar.MOD_ID);

    public static final DeferredItem<Item> TELESCOPE = registerTelescope("telescope");
    public static final DeferredItem<Item> ADVANCED_TELESCOPE = registerTelescope("advanced_telescope");

    public static boolean isTelescope(ItemInstance stack) {
        return stack.is(TELESCOPE.get()) || stack.is(ADVANCED_TELESCOPE.get());
    }

    private static DeferredItem<Item> registerTelescope(String name) {
        return REGISTRY.registerItem(name, p -> new SpyglassItem(p.stacksTo(1)) {
            @Override
            public boolean canPerformAction(@NonNull ItemInstance stack, @NonNull ItemAbility ability) {
                return false;
            }
        });
    }

    @SubscribeEvent
    public static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
        ItemStack spyglass = Items.SPYGLASS.getDefaultInstance();
        ItemStack telescope = TELESCOPE.get().getDefaultInstance();
        ItemStack advanced = ADVANCED_TELESCOPE.get().getDefaultInstance();
        if (event.getParentEntries().contains(spyglass) && event.getSearchEntries().contains(spyglass)) {
            CreativeModeTab.TabVisibility visibility = CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
            event.insertAfter(spyglass, telescope, visibility);
            event.insertAfter(telescope, advanced, visibility);
        } else {
            event.accept(telescope);
            event.accept(advanced);
        }
    }
}
