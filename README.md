# Turbo-NH

Client optimizations for Minecraft 1.7.10 with Forge and UniMixins.

## AllocationProfiler

Run `/turbonh allocations` in a world for a 10-second sample. Use
`/turbonh allocations 30` to choose a duration from 1 to 60 seconds or
`/turbonh allocations stop` to cancel. The command is local and needs no OP.

The chat report shows the combined Java heap allocation rate and the five
most active threads in MiB/s. Only threads with valid counters at both ends
are counted. Short-lived threads can be missed. The rate includes profiler
overhead and does not measure retained heap or GPU memory. The JVM must
provide the ThreadMXBean allocation extension. Sampling is on demand.

## Client settings

Edit the general section of `config/turbonh.cfg` and restart Minecraft.

- `B:renderScratchReuse=true` reuses scaled resolution in the camera render
  path and formatting buffers for classic Forge F3 lines. A replacement HUD
  such as Angelica's grouped debug screen may skip those lines.
- `B:debugLogs=false` controls texture statistics independently of the command.

For comparisons use the same scene, FPS cap and F3 setting across runs.
