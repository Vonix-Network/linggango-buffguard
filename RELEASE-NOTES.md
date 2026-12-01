# Linggango Buff Guard 1.0.0

Server-side fix for a startup hang that left Linggango unable to boot.

**Fixed:**
- **Server freeze at "Preparing spawn area: 100%".** Vanilla's spawn-region preparation loop tests the chunk counter with an equality check (`!= 441`) that an overshooting counter can never satisfy — the loop never exits, the server never reaches "Done," and it never answers commands. The fix clamps the counter so spawn preparation completes.

**Proven in production:** built for Linggango (Vonix Network), where every boot on Dec 1, 2026 stalled at spawn prep after a crash. With this mod in, the first clean boot reached "Done (5.321s)!" and the server has been up since.

**Notes:**
- If your pack has a slow loot-table index (e.g. AdvancedLootInfo), also set `max-tick-time=-1` in `server.properties` — otherwise the 60-second watchdog can kill the server shortly after it finishes booting.
- This release's jar is the exact artifact deployed on Linggango, not a rebuild. SHA-256: `093ada12fca37ffbf14e92dc505f1e272ebcf29b7e20e0e6c97bb12f09abf281`

**Requires:** Minecraft 1.20.1 · Forge 47.x · Java 17 or newer · server-side only (no client mod needed)
