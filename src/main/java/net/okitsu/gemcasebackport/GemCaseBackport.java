package net.okitsu.gemcasebackport;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** The small compatibility addon which supplies the 1.21.1 Gem Case on 1.20.1. */
@Mod(GemCaseBackport.MOD_ID)
public final class GemCaseBackport {

    public static final String MOD_ID = "gemcasebackport";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public GemCaseBackport() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModContent.register(bus);
        NetworkHandler.register();
    }
}
