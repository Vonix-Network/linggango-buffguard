package net.vonix.linggangobuffguard;

import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Server-side entry point for Linggango Buff Guard.
 *
 * <p>Two independent jobs, both server-safe and both no-ops on a client:
 * the mixin config serialises Goety Delight's buff scheduling statics, and this
 * class arms a startup watchdog so a silent stall leaves a thread dump behind.
 */
@Mod(LinggangoBuffGuard.MODID)
public final class LinggangoBuffGuard {

    public static final String MODID = "linggangobuffguard";
    private static final Logger LOGGER = LogManager.getLogger(MODID);

    /** Seconds the server may spend starting before a thread dump is written. */
    private static final long STARTUP_TIMEOUT_SECONDS = 240L;

    public LinggangoBuffGuard() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
        StartupHangWatchdog.arm(STARTUP_TIMEOUT_SECONDS);
        LOGGER.info("[LinggangoBuffGuard] armed; startup watchdog timeout={}s", STARTUP_TIMEOUT_SECONDS);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("[LinggangoBuffGuard] Goety Delight buff scheduling serialisation active");
    }

    @Mod.EventBusSubscriber(modid = LinggangoBuffGuard.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void onServerStarted(final ServerStartedEvent event) {
            StartupHangWatchdog.markServerStarted();
            LOGGER.info("[LinggangoBuffGuard] server reached the started state; watchdog disarmed");
        }
    }
}
