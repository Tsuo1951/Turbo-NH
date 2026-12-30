package com.tsuo1951.turbonh;

import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

/** Samples one integrated server thread without doing stack walks on the tick thread. */
final class ServerSampler implements Runnable {
    private final ThreadMXBean bean;
    private final long id;
    private final long deadline;
    private final Thread worker;
    private final Map<String, Integer> hits = new HashMap<>();
    private volatile boolean stopped;
    private volatile boolean unavailable;
    private int samples;
    private int active;

    ServerSampler(ThreadMXBean bean, long id, long deadline) {
        this.bean = bean;
        this.id = id;
        this.deadline = deadline;
        worker = new Thread(this, "Turbo-NH server sampler");
        worker.setDaemon(true);
    }

    void start() {
        worker.start();
    }

    void stop() {
        stopped = true;
        worker.interrupt();
    }

    @Override
    public void run() {
        try {
            while (!stopped && System.nanoTime() - deadline < 0) {
                // Jitter avoids always observing the same point of a 50 ms tick.
                Thread.sleep(ThreadLocalRandom.current().nextInt(19, 40));
                if (stopped || System.nanoTime() - deadline >= 0) return;
                ThreadInfo info = bean.getThreadInfo(id, 40);
                if (info == null) return;
                record(info);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException | LinkageError ex) {
            unavailable = true;
        }
    }

    private synchronized void record(ThreadInfo info) {
        if (stopped) return;
        samples++;
        if (info.getThreadState() != Thread.State.RUNNABLE) return;
        for (StackTraceElement frame : info.getStackTrace()) {
            String name = frame.getClassName();
            if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("sun.")
                || name.startsWith("jdk.") || name.startsWith("com.sun.")) continue;
            active++;
            hits.merge(name + "." + frame.getMethodName(), 1, Integer::sum);
            break;
        }
    }

    synchronized void report(ICommandSender sender) {
        if (unavailable) send(sender, "A JVM interrompeu a leitura das pilhas.");
        send(sender, active + "/" + samples + " amostras ativas com método identificado.");
        if (active == 0) return;
        send(sender, "Frequência nas pilhas ativas (não mede bytes por método):");
        hits.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(5).forEach(entry -> {
                String key = entry.getKey();
                int split = key.lastIndexOf('.', key.lastIndexOf('.') - 1);
                send(sender, String.format(Locale.ROOT, "%.1f%% %s",
                    100.0 * entry.getValue() / active, key.substring(split + 1)));
            });
    }

    private static void send(ICommandSender sender, String message) {
        sender.addChatMessage(new ChatComponentText("[Turbo-NH] " + message));
    }
}
