# Changelog — Spawn Prep Hang Fix

All notable changes to this mod are recorded here. This project follows the
`x.y.z` scheme used by the other Vonix Linggango patches.

## Rename — 2026-12-04

Renamed from **Linggango Buff Guard** to **Spawn Prep Hang Fix** for the
CurseForge release. The old name described the server the mod was built for,
not the fix: this release has never shipped a buff-related change (the Goety
Delight buff-scheduling defect below remains diagnosed, not shipped). The mod
id (`linggangobuffguard`) is unchanged, existing installs update in place, and
the code is identical to the 1.0.0 release below — this entry accompanies a
fresh CI rebuild under the new name.

## 1.0.0 — 2026-12-01

First release. Fixes the two independent defects that kept Linggango from
finishing startup after the 2026-12-01 03:18 crash.

**Release asset correction (2026-12-01):** the v1.0.0 release asset was
re-uploaded with the jar actually running on Linggango (SHA-256
`72e70d517f61855af842faca494195d250352662207fe5db55f631fdbc7dbaed`). The
first uploaded jar's mod description wrongly implied the buff-scheduling fix
below had shipped; the code is identical — only the description and one log
line were corrected. The buff-scheduling defect remains diagnosed, not
shipped.

### Fixed — startup never completed (`prepareLevels` spin)

Minecraft 1.20.1 waits for the spawn region with an equality test:

```java
while (serverChunkCache.getTickingGenerated() != 441) {
    this.nextTickTime = Util.getMillis() + 10L;
    this.waitUntilNextTick();
}
```

`441` is exactly the number of ticking chunks a 21×21 start region produces.
Because the comparison is `!=` and not `<`, any chunk that becomes ticking while
the loop runs pushes the counter past 441 and the equality can never hold again.
The loop then sleeps ten milliseconds at a time forever: no exception, no log
line, no `Done`, CPU near zero, server thread parked in
`Unsafe.park`.

On Linggango the counter reached `480`, `506` and `522` on three separate boots
— `MixinHoglinTasks` forces extra chunks to full status while the spawn region
is being prepared, which is what tips the counter past the target.

`SpawnRegionLoopFixMixin` redirects the sampler call inside `prepareLevels` and
clamps the reported value at 441. The counter is read against a limit, and the
loop terminates as soon as at least 441 chunks are ticking. Nothing exits
earlier than vanilla would, so the spawn region is still fully prepared.

Evidence: `Done (5.563s)`, `Done (5.725s)` and `Done (5.321s)` on boots that
previously stalled indefinitely, with the guard logging the observed counter
each time.

### Diagnosed, not yet shipped — buff scheduling data structures are not thread-safe

Goety Delight 1.5.0fix4 keeps buff scheduling in two static structures:

```java
private static final PriorityQueue<ScheduledBuffTick> BUFF_TICK_QUEUE =
        new PriorityQueue<>(Comparator.comparingLong(ScheduledBuffTick::tick)
                                      .thenComparingLong(ScheduledBuffTick::sequence));
private static final Set<LivingEntity> SCHEDULED_ENTITIES =
        Collections.newSetFromMap(new IdentityHashMap<>());
```

Both are written from `schedule()` / `applyBuff()`, which this pack reaches from
entity capability attach and NBT deserialize callbacks on asynchronous
chunk-loading workers, and read/mutated from `onServerTick()` on the server tick
thread. Neither structure is synchronised.

Observed failure: a null element surfaced at the root of the heap, so
`Comparator.comparingLong` dereferenced it during `poll()` and threw out of
`ServerTickEvent`, killing the server. Recorded as
`crash-2026-12-01_03.18.05-server.txt` and `crash-2026-11-26_01.06.10-server.txt`,
both at `BuffSystem.java:141`.

`BuffSystemQueueReplacementMixin` (written, removed from this build because it
has not completed a boot gate) redirects every `GETSTATIC` of both fields to
concurrency-safe replacements:

* `SafeStructures.SafeBuffQueue` — a `PriorityQueue` subclass with every
  accessor synchronised, preserving the comparator the mod itself built and
  discarding a null heap root instead of throwing on it.
* `SafeStructures.SafeEntitySet` — a synchronised, identity-backed set, so
  `add()` stays an atomic single-shot scheduling primitive.

Buff timing, ordering and per-entity dedupe semantics are unchanged; only the
sharing discipline is. `require = 1` on each redirect means a future Goety
Delight build that renames either field fails loudly at load instead of
silently leaving the crash in place.

### Added — startup hang diagnostics

`StartupHangWatchdog` runs on a daemon thread and, if the server has not reached
`ServerStartedEvent` within 240 seconds, writes a full `ThreadMXBean` dump
(threads, states, monitors, synchronisers, deadlock detection) to
`logs/linggango-hang-<timestamp>.txt` and logs a per-thread summary line.

Diagnostic only: it never cancels startup and never exits the JVM. It exists
because a stalled `prepareLevels` leaves no evidence — the log simply stops.

### Notes

* Server-side only. No client mod is required and vanilla clients can join.
* `displayTest = IGNORE_SERVER_VERSION`, so the mod is not advertised to clients.
* If Goety Delight is absent the buff redirects do not resolve; the mod's
  dependency on it is declared optional.
