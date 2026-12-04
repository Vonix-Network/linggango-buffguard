# Spawn Prep Hang Fix 1.0.0

Server-side fix for a startup hang that can leave a Forge 1.20.1 server unable to boot.

**Fixed:**
- **Server freeze at "Preparing spawn area: 100%".** Vanilla's spawn-region preparation loop tests the chunk counter with an equality check (`!= 441`) that an overshooting counter can never satisfy — the loop never exits, the server never reaches "Done," and it never answers commands. The fix clamps the counter so spawn preparation completes.
- **Added:** a startup watchdog that writes a full thread dump to `logs/` if the server has not started within 240 seconds, so a stall leaves evidence instead of a silently frozen log.

**Proven in production:** built for Linggango (Vonix Network), where every boot on Dec 1, 2026 stalled at spawn prep after a crash. With this mod in, the first clean boot reached "Done (5.321s)!" and the server has been up since.

**Notes:**
- If your pack has a slow loot-table index (e.g. AdvancedLootInfo), also set `max-tick-time=-1` in `server.properties` — otherwise the 60-second watchdog can kill the server shortly after it finishes booting.
- Renamed from "Linggango Buff Guard" for the CurseForge release — the name now describes the fix. The mod id is unchanged, and this release is a fresh CI build of the same 1.0.0 code that has been running on Linggango since Dec 1, 2026.

**Requires:** Minecraft 1.20.1 · Forge 47.x · Java 17 or newer · server-side only (no client mod needed)
