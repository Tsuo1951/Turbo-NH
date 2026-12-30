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

### Integrated server

Run `/turbonh allocations server 30` in a local world. The optional duration
defaults to 30 seconds (1–60). The same stop command cancels either mode.
The report includes the server thread allocation rate, coordinate cache hits
and the five most frequent methods in active stack samples. Each runnable
sample contributes its first non-JDK frame, up to 40 frames deep. Percentages
show sample frequency, not memory attributed to individual methods.
Sampling adds overhead and can miss short calls. Keep the game unpaused.

## Client settings

Edit the general section of `config/turbonh.cfg` and restart Minecraft.

- `B:serverAllocationReducer=true` reuses up to 256 chunk coordinate keys per
  thread for Forge's forced-chunk check during integrated server entity updates.
  The forced status is queried every time. No ticks or updates are skipped.
  Zero observed lookups can mean no eligible updates or a replaced code path.
- `B:renderScratchReuse=true` reuses scaled resolution in the camera render
  path and formatting buffers for classic Forge F3 lines. A replacement HUD
  such as Angelica's grouped debug screen may skip those lines.
- `B:debugLogs=false` controls texture statistics independently of the command.

For comparisons use the same scene, FPS cap and F3 setting across runs.
