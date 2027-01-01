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

### Allocation sites (Java Flight Recorder)

Run `/turbonh allocations methods 30` to sample allocations on the integrated
server with JFR. The command also reports the measured thread allocation rate
and both key cache hit rates. After sampling, the recording is processed in
a background thread and its temporary file is deleted.

JFR's weighted samples estimate bytes attributed to the allocation stack.
The five selected methods report inclusive weights, so their totals may
overlap. The top five allocation sites show the first frame of each sampled
stack. Missing/short stacks and weighted sampling make this an estimate,
not an exact byte count per method. The thread allocation rate still uses
the JVM's byte counter. Java runtimes without JFR allocation samples
automatically fall back to the server stack sampler.

## Client settings

Edit the general section of `config/turbonh.cfg` and restart Minecraft.

- `B:serverAllocationReducer=true` reuses up to 4,096 chunk coordinate keys per
  thread in a four-way set-associative cache for Forge's forced-chunk check during integrated server entity updates.
  The forced status is queried every time. No ticks or updates are skipped.
  Zero observed lookups can mean no eligible updates or a replaced code path.
- `B:tileEntityKeyReuse=true` reuses up to 4,096 chunk-local position keys
  per thread for tile entity lookup and invalidation checks. Tile entities
  and lookup results are never cached, and map insertion keys are unchanged.
- `B:renderScratchReuse=true` reuses scaled resolution in the camera render
  path and formatting buffers for classic Forge F3 lines. A replacement HUD
  such as Angelica's grouped debug screen may skip those lines.
- `B:debugLogs=false` controls texture statistics independently of the command.

For comparisons use the same scene, FPS cap and F3 setting across runs.

The vanilla chunk existence lookup already uses a primitive long key.
Hodgepodge can optimize active chunk iteration and spawning, so Turbo-NH
does not replace those paths. Collision and relight routines remain
unchanged pending allocation evidence.

## GTNH client rendering

These switches are in the `render` section of `config/turbonh.cfg` and default
to true. Restart after changing them. The late mixin loader selects targets
by mod ID on the physical client. GT5-Unofficial is compile-only.

- `hintBatching` counts visible StructureLib hint cubes for size-based flushes.
  At most 112 cubes (4,032 triangle vertices) fit in a batch. Depth changes
  and the final flush still use StructureLib's own code. Transparent faces
  and their draw order are preserved.
- `bioVatCulling` skips BartWorks Bio Vat color and tile lookups when every
  neighbor is the same Bio Fluid block. Boundaries, subclasses and forced
  all-face rendering keep the original path. This saves CPU work on interiors
  that already emitted no faces. Boundary cells pay extra neighbor reads.
- `fluidIcons` replaces the temporary stream in GregTech's fluid display item
  with direct still-icon lookup, including the water fallback. No sprite
  references survive a resource reload.
- `toolBars` combines durability and charge quads for GregTech tools on the
  item atlas. Single bars and other atlases keep the original drawing path.

Source targets reviewed for GTNH 2.9.1 and 2.9.3 include StructureLib 1.4.47
and GT5-Unofficial 5.09.54.275 and 5.09.54.279. No generic terrain hooks,
machine display-list cache or fusion geometry override are installed.
