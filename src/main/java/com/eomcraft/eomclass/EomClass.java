package com.eomcraft.eomclass;

import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.network.Network;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(EomClass.MOD_ID)
public final class EomClass {
    public static final String MOD_ID = "eomcraft_class";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EomClass() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ClassConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClassConfig.CLIENT_SPEC);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Network::register);
    }
}
