# Deployment record — Linggango Buff Guard 1.0.0

## Deployed artifact

| Field | Value |
|---|---|
| File on server | `/mods/linggangobuffguard-1.0.0.jar` |
| Size | 13,727 bytes |
| SHA-256 | `093ada12fca37ffbf14e92dc505f1e272ebcf29b7e20e0e6c97bb12f09abf281` |
| Deployed | 2026-12-01 12:19 EST |
| Proven by | boot reaching `Done (5.321s)` at 12:35:43 EST, stable afterwards |

The exact deployed bytes are preserved at `artifacts/linggangobuffguard-1.0.0-deployed.jar`.

## Rebuild provenance

Rebuilding from `HEAD` produces SHA-256 `72e70d517f61855af842faca494195d250352662207fe5db55f631fdbc7dbaed`
(13,674 bytes). Byte comparison against the deployed jar:

* **identical** — `mixin/SpawnRegionLoopFixMixin.class`, `StartupHangWatchdog.class`,
  `SafeStructures*.class`, `LinggangoBuffGuard$ForgeEvents.class`,
  `mixins.linggangobuffguard.json`, refmap, `MANIFEST.MF`, `pack.mcmeta`
* **differs** — `LinggangoBuffGuard.class` (one log line: the startup banner now
  says "spawn-region loop guard active" instead of the stale
  "Goety Delight buff scheduling serialisation active"), and the `mods.toml`
  description text

The functional fix is byte-identical. A rebuild is therefore safe to deploy at
the next planned restart; it was **not** hot-swapped because a player was online
and the delta is cosmetic only.

## Rollback

Delete `/mods/linggangobuffguard-1.0.0.jar` and restore `server.properties`
`max-tick-time=60000` (backup of the original at `artifacts/server.properties.orig`).
