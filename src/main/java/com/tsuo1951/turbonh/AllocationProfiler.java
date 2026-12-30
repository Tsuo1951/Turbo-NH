package com.tsuo1951.turbonh;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

/** Client-only command. The optional management API is linked only on demand. */
public final class AllocationProfiler extends CommandBase {
    private Sample sample;
    private MethodAllocationSampler pendingMethods;
    private long pendingServerId;
    private long duration;
    private volatile long serverThreadId;

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) serverThreadId = Thread.currentThread().getId();
    }

    @Override
    public String getCommandName() {
        return "turbonh";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/turbonh allocations [server|methods] [1-60] ou /turbonh allocations stop";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public int compareTo(Object other) {
        return getCommandName().compareTo(((ICommand) other).getCommandName());
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        boolean methods = args.length >= 2 && "methods".equalsIgnoreCase(args[1]);
        boolean server = methods || (args.length >= 2 && "server".equalsIgnoreCase(args[1]));
        int timeIndex = server ? 2 : 1;
        if (args.length < 1 || args.length > timeIndex + 1 || !"allocations".equalsIgnoreCase(args[0])) {
            say(sender, getCommandUsage(sender));
            return;
        }
        if (args.length == 2 && "stop".equalsIgnoreCase(args[1])) {
            finish(sender, false);
            cancelPending();
            say(sender, "Medição inativa.");
            return;
        }
        if (sample != null || pendingMethods != null) {
            say(sender, "Medição em andamento. Para cancelar, use /turbonh allocations stop");
            return;
        }
        long target = server ? serverThreadId : 0;
        if (server && (!Minecraft.getMinecraft().isIntegratedServerRunning() || target == 0)) {
            say(sender, "Abra um mundo local e aguarde o primeiro tick do servidor.");
            return;
        }
        int seconds = server ? 30 : 10;
        if (args.length > timeIndex) {
            try {
                seconds = Integer.parseInt(args[timeIndex]);
            } catch (NumberFormatException ignored) {
                seconds = 0;
            }
        }
        if (seconds < 1 || seconds > 60) {
            say(sender, getCommandUsage(sender));
            return;
        }
        duration = seconds * 1_000_000_000L;
        say(sender, (server ? "Analisando servidor integrado por " : "Medindo alocações por ") + seconds + " s...");
        try {
            sample = new Sample();
            sample.start(target, duration, methods, sender);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            finish(sender, false);
            say(sender, "Contadores de alocação indisponíveis nesta JVM (" + ex.getClass().getSimpleName() + ").");
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null && serverThreadId != 0) serverThreadId = 0;
        if (pendingMethods != null) {
            if (mc.thePlayer == null || mc.theWorld == null || !mc.isIntegratedServerRunning()
                || pendingServerId != serverThreadId) {
                cancelPending();
            } else {
                List<String> result = pendingMethods.result();
                if (result != null) {
                    for (String line : result) say(mc.thePlayer, line);
                    pendingMethods = null;
                }
            }
        }
        if (sample == null) return;
        if (mc.thePlayer == null || mc.theWorld == null
            || (sample.stats != null && (!mc.isIntegratedServerRunning() || sample.ids[0] != serverThreadId))) {
            finish(null, false);
        } else if (System.nanoTime() - sample.started >= duration) {
            finish(mc.thePlayer, true);
        }
    }

    private void cancelPending() {
        if (pendingMethods != null) {
            pendingMethods.finish(false);
            pendingMethods = null;
        }
    }

    private void finish(ICommandSender sender, boolean report) {
        Sample current = sample;
        sample = null;
        if (current == null) return;
        try {
            if (report) {
                current.report(sender);
                if (current.methods != null) {
                    current.methods.finish(true);
                    pendingMethods = current.methods;
                    pendingServerId = current.ids[0];
                    current.methods = null;
                    say(sender, "Processando relatório de alocações JFR...");
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            say(sender, "A JVM interrompeu a leitura dos contadores.");
        } finally {
            try {
                current.restore();
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
                if (sender != null) say(sender, "Não foi possível restaurar o contador da JVM.");
            }
        }
    }

    private static void say(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText("[Turbo-NH] " + text));
    }

    private static final class Sample {
        private final java.lang.management.ThreadMXBean bean =
            java.lang.management.ManagementFactory.getThreadMXBean();
        private Method readBytes;
        private Method setEnabled;
        private boolean enabledHere;
        private long started;
        private long[] ids;
        private long[] before;

        private ServerSampler server;
        private MethodAllocationSampler methods;
        private ServerAllocationReducer.Stats stats;

        void start(long target, long duration, boolean methodMode, ICommandSender sender) throws ReflectiveOperationException {
            // Android runtimes may omit jdk.management. Resolve the public extension only on request.
            Class<?> api = Class.forName("com.sun.management.ThreadMXBean");
            if (!api.isInstance(bean) || !((Boolean) api.getMethod("isThreadAllocatedMemorySupported").invoke(bean))) {
                throw new UnsupportedOperationException();
            }
            readBytes = api.getMethod("getThreadAllocatedBytes", long[].class);
            if (!((Boolean) api.getMethod("isThreadAllocatedMemoryEnabled").invoke(bean))) {
                setEnabled = api.getMethod("setThreadAllocatedMemoryEnabled", boolean.class);
                setEnabled.invoke(bean, true);
                enabledHere = true;
            }
            if (methodMode && target != 0) {
                try {
                    methods = new MethodAllocationSampler(target);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    say(sender, "JFR indisponível nesta JVM. Usando amostras de pilhas e contador da thread.");
                }
            }
            ids = target == 0 ? bean.getAllThreadIds() : new long[] { target };
            before = (long[]) readBytes.invoke(bean, (Object) ids);
            started = System.nanoTime();
            if (target != 0) {
                if (before[0] < 0) throw new IllegalStateException();
                if (methods == null) {
                    server = new ServerSampler(bean, target, started + duration);
                    server.start();
                }
                stats = ServerAllocationReducer.begin(target);
            }
        }

        void restore() throws ReflectiveOperationException {
            try {
                if (stats != null) ServerAllocationReducer.end();
                if (server != null) server.stop();
                if (methods != null) methods.finish(false);
            } finally {
                if (enabledHere) setEnabled.invoke(bean, false);
            }
        }

        void report(ICommandSender sender) throws ReflectiveOperationException {
            long[] after = (long[]) readBytes.invoke(bean, (Object) ids);
            double seconds = (System.nanoTime() - started) / 1.0e9;
            double divisor = seconds * 1048576.0;
            if (stats != null) {
                if (after[0] >= before[0]) {
                    say(sender, String.format(Locale.ROOT, "Server thread: %.2f MiB/s em %.1f s",
                        (after[0] - before[0]) / divisor, seconds));
                } else {
                    say(sender, "Leitura final do servidor indisponível.");
                }
                if (!ServerAllocationReducer.enabled) {
                    say(sender, "Cache de coordenadas desativado.");
                } else if (stats.lookups == 0) {
                    say(sender, "Nenhuma consulta ao cache observada.");
                } else {
                    long hits = stats.hits;
                    long lookups = stats.lookups;
                    say(sender, String.format(Locale.ROOT, "Coordenadas reutilizadas: %d/%d (%.1f%%)",
                        hits, lookups, hits * 100.0 / lookups));
                }
                if (!ServerAllocationReducer.tileKeysEnabled) {
                    say(sender, "Cache de TileEntities desativado.");
                } else {
                    long hits = stats.tileHits;
                    long lookups = stats.tileLookups;
                    say(sender, String.format(Locale.ROOT, "Coordenadas de TileEntities reutilizadas: %d/%d (%.1f%%)",
                        hits, lookups, lookups == 0 ? 0.0 : hits * 100.0 / lookups));
                }
                if (server != null) server.report(sender);
                return;
            }
            long total = 0;
            int measured = 0;
            List<Integer> active = new ArrayList<>();
            for (int i = 0; i < ids.length; i++) {
                if (before[i] < 0 || after[i] < before[i]) continue;
                measured++;
                long delta = after[i] - before[i];
                total += delta;
                if (delta > 0) active.add(i);
            }
            if (measured == 0) {
                say(sender, "Nenhuma thread com duas leituras válidas.");
                return;
            }
            active.sort((a, b) -> Long.compare(after[b] - before[b], after[a] - before[a]));
            say(sender, String.format(Locale.ROOT, "%.2f MiB/s em %.1f s (%d threads medidas)",
                total / divisor, seconds, measured));
            for (int rank = 0; rank < Math.min(5, active.size()); rank++) {
                int i = active.get(rank);
                java.lang.management.ThreadInfo info = bean.getThreadInfo(ids[i], 0);
                String name = info == null ? "Thread " + ids[i] : info.getThreadName();
                say(sender, String.format(Locale.ROOT, "%s: %.2f MiB/s", name, (after[i] - before[i]) / divisor));
            }
        }
    }
}
