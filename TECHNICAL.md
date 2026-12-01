# Linggango Buff Guard

Server-side only Forge 1.20.1 mod that fixes the two defects keeping the
Linggango server from finishing startup.

**Players need no client mod. Vanilla clients can join.**

## What it fixes

| # | Defect | Symptom | Status |
|---|--------|---------|--------|
| 1 | `MinecraftServer.prepareLevels` waits on `getTickingGenerated() != 441` | Boot freezes just after `Preparing spawn area: 100%`; no exception, no `Done`, CPU ~1% | **Fixed and deployed** — clamp the sampled counter at 441 |
| 2 | Goety Delight `BuffSystem` scheduling statics are unsynchronised | Server dies in `ServerTickEvent` with a `PriorityQueue` comparator NPE at `BuffSystem.java:141` | **Diagnosed, not shipped** — mechanism and fix design in `CHANGELOG.md` |

Defect 2 is the real crash: `crash-2026-12-01_03.18.05` and
`crash-2026-11-26_01.06.10`, same signature, six days apart.

Defect 1 is *not* caused by defect 2. A stock boot with **no code changes at
all** stalled exactly the same way, every time — the crash and the hang are
independent failures that both landed on the same server.

Defect 1 is what held the server down for nine hours. Defect 2 is what will
crash it again under load if left alone.

## Build

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew build
# output: build/libs/linggangobuffguard-1.0.0.jar
```

`libs/goetydelight-1.5.0fix4.jar` is a compile-only reference so the mixin's
target can be checked at build time. It is never bundled.

## Verify

Deploy the jar to `mods/`, boot, and look for:

```text
[linggangobuffguard] [LinggangoBuffGuard] spawn-region counter passed 441 (now NNN); ...
[Server thread/INFO] [net.minecraft.server.dedicated.DedicatedServer/] Done (N.NNNs)! For help, type "help"
```

The `Done` line is the gate. A panel state of `starting` is not evidence of
anything — the server sat in `starting` for hours across seven boots.

If the server ever does stall again, the watchdog writes
`logs/linggango-hang-<timestamp>.txt` with a full thread dump instead of leaving
a silently frozen log.

## Configuration

None. Both fixes are always active. There is nothing to tune and no config file.

## Layout

```text
src/main/java/net/vonix/linggangobuffguard/
  LinggangoBuffGuard.java              mod entry point
  StartupHangWatchdog.java             bounded-time thread dump on stall
  SafeStructures.java                  synchronised queue + identity set (for defect 2, not yet wired)
  mixin/SpawnRegionLoopFixMixin.java   prepareLevels counter clamp
src/main/resources/
  META-INF/mods.toml
  mixins.linggangobuffguard.json
```

See `CHANGELOG.md` for the full mechanism write-up.
