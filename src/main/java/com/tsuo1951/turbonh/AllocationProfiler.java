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
    private long duration;

    @Override
    public String getCommandName() {
        return "turbonh";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/turbonh allocations [1-60|stop]";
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
        if (args.length < 1 || args.length > 2 || !"allocations".equalsIgnoreCase(args[0])) {
            say(sender, getCommandUsage(sender));
            return;
        }
        if (args.length == 2 && "stop".equalsIgnoreCase(args[1])) {
            finish(sender, false);
            say(sender, "Medição inativa.");
            return;
        }
        if (sample != null) {
            say(sender, "Medição em andamento. Para cancelar, use /turbonh allocations stop");
            return;
        }
        int seconds = 10;
        if (args.length == 2) {
            try {
                seconds = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {
                seconds = 0;
            }
        }
        if (seconds < 1 || seconds > 60) {
            say(sender, getCommandUsage(sender));
            return;
        }
        duration = seconds * 1_000_000_000L;
        say(sender, "Medindo alocações por " + seconds + " s...");
        try {
            sample = new Sample();
            sample.start();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            finish(sender, false);
            say(sender, "Contadores de alocação indisponíveis nesta JVM (" + ex.getClass().getSimpleName() + ").");
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (sample == null || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            finish(null, false);
        } else if (System.nanoTime() - sample.started >= duration) {
            finish(mc.thePlayer, true);
        }
    }

    private void finish(ICommandSender sender, boolean report) {
        Sample current = sample;
        sample = null;
        if (current == null) return;
        try {
            if (report) current.report(sender);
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

        void start() throws ReflectiveOperationException {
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
            ids = bean.getAllThreadIds();
            before = (long[]) readBytes.invoke(bean, (Object) ids);
            started = System.nanoTime();
        }

        void restore() throws ReflectiveOperationException {
            if (enabledHere) setEnabled.invoke(bean, false);
        }

        void report(ICommandSender sender) throws ReflectiveOperationException {
            long[] after = (long[]) readBytes.invoke(bean, (Object) ids);
            double seconds = (System.nanoTime() - started) / 1.0e9;
            double divisor = seconds * 1048576.0;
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
