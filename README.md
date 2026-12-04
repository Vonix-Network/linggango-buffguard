# Spawn Prep Hang Fix

Server-side fix for a Minecraft Forge 1.20.1 startup hang: the server freezes at **"Preparing spawn area: 100%"** and never finishes booting.

## The problem

Vanilla's spawn-region preparation loop (`MinecraftServer.prepareLevels`) waits for the initial chunk counter to land *exactly* on its target, testing with an equality check. When the counter overshoots that target, the check can never pass — the loop spins forever, the server never reaches "Done," and it never answers commands. The process looks alive but is permanently stuck.

## The fix

A single narrow Mixin clamps the spawn-region counter so the preparation loop completes. Nothing else is touched — no gameplay, worldgen, or tick behaviour changes. The mod also arms a startup watchdog: if the server has not finished starting within 240 seconds, it writes a full thread dump to `logs/` so a stall like this leaves evidence instead of a silently frozen log.

## Proven in production

Built for **Linggango** (Vonix Network). On Dec 1, 2026 the server crashed and then stalled on every boot at spawn prep for hours. With this mod installed, the next boot reached `Done (5.321s)!` and the server has been up since.

## Requirements

- Minecraft **1.20.1**
- Forge **47.x**
- Java **17 or newer**
- Server-side only — players do not need this mod

## Installation

Drop `linggangobuffguard-1.0.0.jar` into your server's `mods` folder and start the server.

## Note for large packs

If your pack has a slow loot-table index (e.g. AdvancedLootInfo), also set `max-tick-time=-1` in `server.properties` — otherwise the 60-second server watchdog can kill the server shortly after it finishes booting.

## History

This mod was originally released as **Linggango Buff Guard**, named after the server it was built for. It was renamed to **Spawn Prep Hang Fix** for its CurseForge release, because the name describes what it actually fixes: it has never shipped a buff-related fix (that separate Goety Delight defect is diagnosed in `CHANGELOG.md`, not shipped). The mod id (`linggangobuffguard`) is unchanged, so existing installs update in place.

## License

© 2026 Vonix Network. All rights reserved.
