# Deployment record — Linggango Buff Guard 1.0.0

## Release artifact (v1.0.0)

| Field | Value |
|---|---|
| File | `linggangobuffguard-1.0.0.jar` |
| Size | 13,674 bytes |
| SHA-256 | `72e70d517f61855af842faca494195d250352662207fe5db55f631fdbc7dbaed` |
| Mixins registered | `SpawnRegionLoopFixMixin` only |
| BuffSystem claims in jar metadata | none |

This is the artifact attached to the `v1.0.0` GitHub release and the one deployed
to Linggango.

## Why this supersedes the first deploy

An earlier artifact (13,727 B, SHA-256 `093ada12…f281`) reached `Done (5.321s)`
and was the first successful boot. Its `mods.toml` description still advertised
the Goety Delight `BuffSystem` fix, which was **not** in that build — the mixin
config registered only `SpawnRegionLoopFixMixin` and nothing else.

The functional bytecode was already correct; only the shipped description
overclaimed. The jar was rebuilt with corrected metadata and **re-gated on the
live server before release**, rather than editing the record to match a jar that
lied about itself.

## Re-gate evidence (corrected artifact)

Boot 2026-12-01 13:26:38 EST, 0 players online:

```
13:27:12.123 [LinggangoBuffGuard] armed; startup watchdog timeout=240s
13:27:38.403 [LinggangoBuffGuard] spawn-region loop guard active
13:28:02.529 Done (6.052s)! For help, type "help"
13:28:10.829 [ali] Evaluating 605 global loot modifiers against 3115 pages ...
13:29:05.897 [ali] No trades defined for minecraft:none   <- ALI index completed, ~55s
13:29:11.286 Can't keep up! Running 2012ms or 40 ticks behind  <- transient, settled
13:29:42.076 There are 0 of a max of 20 players online:
```

* `Done` reached.
* Server thread demonstrably alive after `Done` (repeated `There are N of a max`
  from our own `list` command, plus a Cupboard config load).
* ALI's slow loot index completed in ~55 s without tripping a watchdog, because
  `max-tick-time=-1` is live.
* No crash report created. Latest on disk remains `12.31.22`, a pre-fix test
  artifact rather than a production incident.

### Note on the clamp line

This boot did **not** print `spawn-region counter passed 441`. The clamp is
conditional: it logs only when the sampled counter exceeds 441. Whether the
counter overshoots is a race dependent on how many extra chunks
`MixinHoglinTasks` forces to FULL while the spawn region is being prepared.

Earlier boots observed 480, 506 and 522 and clamped; this boot did not overshoot
and left the loop natively after `Done (6.052s)`. Both outcomes are correct — the
guard covers a race, it does not rewrite the loop deterministically. The guard
itself is proven loaded by the `spawn-region loop guard active` line.

## Rollback

* Delete `/mods/linggangobuffguard-1.0.0.jar`.
* Restore `server.properties` `max-tick-time=60000` — the original value,
  preserved at `artifacts/server.properties.orig`.

## Operational caveat

`max-tick-time=-1` is required in practice. AdvancedLootInfo's loot-table index
takes ~55 s at ServerStarting on this pack, which exceeds the 60 s default tick
watchdog. With `max-tick-time=60000` the server reaches `Done` and is then killed
about 60 s later by `ServerHangWatchdog`; that was observed directly and is why
the value was changed. Setting it to `-1` means a genuinely wedged tick will no
longer self-terminate. The trade-off is deliberate and reversible.
