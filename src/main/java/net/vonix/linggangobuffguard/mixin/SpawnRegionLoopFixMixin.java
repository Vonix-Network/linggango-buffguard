package net.vonix.linggangobuffguard.mixin;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;

/**
 * Stops the spawn-region preparation loop from spinning forever.
 *
 * <p>{@code MinecraftServer.prepareLevels} waits for the start-region ticket to
 * finish with:
 *
 * <pre>{@code
 * while (serverchunkcache.getTickingGenerated() != 441) {
 *     this.nextTickTime = Util.getMillis() + 10L;
 *     this.waitUntilNextTick();
 * }
 * }</pre>
 *
 * <p>{@code 441} is the exact number of ticking chunks a 21x21 start region
 * produces, and the comparison is {@code !=} rather than {@code <}. Any chunk
 * that becomes ticking while the loop runs — a forced chunk, a chunk pushed to
 * full by a pre-generator, or a chunk a threaded worldgen mod promotes twice —
 * takes the counter past 441, and the equality can never hold again. The loop
 * then sleeps ten milliseconds at a time forever: no exception, no log line, no
 * "Done", CPU near zero. That is exactly the stall this server has shown on
 * every boot since 2026-12-01 03:18.
 *
 * <p>The redirect clamps the observed count at the target so the loop terminates
 * as soon as at least 441 chunks are ticking. It never makes the loop exit
 * earlier than vanilla would, so the spawn region is still fully prepared.
 */
@Mixin(MinecraftServer.class)
public abstract class SpawnRegionLoopFixMixin {

    @Unique
    private static final Logger BSG_LOGGER = LogManager.getLogger("linggangobuffguard");

    @Unique
    private static final int BSG_SPAWN_REGION_CHUNKS = 441;

    @Unique
    private static volatile int bsg$maxObserved;

    @Unique
    private static volatile boolean bsg$overrideLogged;

    @Redirect(
            method = "prepareLevels",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerChunkCache;getTickingGenerated()I"
            ),
            require = 1
    )
    private int bsg$clampTickingGenerated(final ServerChunkCache chunkCache) {
        int actual = chunkCache.getTickingGenerated();
        if (actual > bsg$maxObserved) {
            bsg$maxObserved = actual;
        }
        if (actual > BSG_SPAWN_REGION_CHUNKS) {
            if (!bsg$overrideLogged) {
                bsg$overrideLogged = true;
                BSG_LOGGER.warn("[LinggangoBuffGuard] spawn-region counter passed {} (now {}); "
                        + "vanilla's '!= {}' loop would never exit. Clamping to {} so startup can finish.",
                        BSG_SPAWN_REGION_CHUNKS, actual, BSG_SPAWN_REGION_CHUNKS, BSG_SPAWN_REGION_CHUNKS);
            }
            return BSG_SPAWN_REGION_CHUNKS;
        }
        return actual;
    }
}
