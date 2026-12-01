package com.mrsun.purplehand;

import com.mrsun.purplehand.entity.ViolaEntity;
import com.mrsun.purplehand.registry.ModEntities;
import com.mrsun.purplehand.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ViolaMod.MODID)
public class ViolaMod {
    public static final String MODID = "mrsun1234567";

    public ViolaMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        bus.addListener(this::onAttributes);
        bus.addListener(this::onCreativeTab);
    }

    private void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.VIOLA.get(), ViolaEntity.createAttributes().build());
    }

    private void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(ModItems.VIOLA_SPAWN_EGG);
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(ModItems.VIOLA_TROPHY);
    }
}
