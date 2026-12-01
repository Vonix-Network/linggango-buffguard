# Changelog

All notable changes to Linggango Buff Guard are documented here.

## [1.0.0] - 2026-12-01

Initial release.

- Fix: server startup hang at "Preparing spawn area: 100%" — vanilla's spawn-region preparation loop tests the chunk counter with an equality check that an overshooting counter can never satisfy, so the loop never exits and the server never finishes booting. The mixin clamps the counter so preparation completes.
- Proven in production on Linggango (Vonix Network): first clean boot after the fix reached "Done" in 5.3s after a morning of stalled boots.
- Note: packs with a slow loot-table index (e.g. AdvancedLootInfo) should also set `max-tick-time=-1` in `server.properties`, or the 60s watchdog can kill the server shortly after Done.

[1.0.0]: https://github.com/Vonix-Network/linggango-buffguard/releases/tag/v1.0.0
