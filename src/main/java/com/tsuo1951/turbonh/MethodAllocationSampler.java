package com.tsuo1951.turbonh;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Optional JFR allocation sampling via public APIs so Java 8 can still load the mod. */
final class MethodAllocationSampler {
    private static final String[] OWNERS = {
        "net.minecraft.world.WorldServer", "net.minecraft.world.gen.ChunkProviderServer",
        "net.minecraft.block.Block", "net.minecraft.world.World", "net.minecraft.entity.Entity"
    };
    private static final String[] SRG = {
        "func_147456_g", "func_73149_a", "func_149743_a", "func_147467_a", "func_70091_d"
    };
    private static final String[] MCP = {
        "func_147456_g", "chunkExists", "addCollisionBoxesToList", "func_147467_a", "moveEntity"
    };

    private final long threadId;
    private final Class<?> recordingClass;
    private final Object recording;
    private long startedAt;
    private boolean finishing;
    private volatile boolean cancelled;
    private volatile List<String> result;

    MethodAllocationSampler(long threadId) throws ReflectiveOperationException {
        this.threadId = threadId;
        recordingClass = Class.forName("jdk.jfr.Recording");
        Class<?> flightRecorder = Class.forName("jdk.jfr.FlightRecorder");
        if (!Boolean.TRUE.equals(flightRecorder.getMethod("isAvailable").invoke(null))) {
            throw new UnsupportedOperationException("JFR unavailable");
        }
        Class<?> eventType = Class.forName("jdk.jfr.EventType");
        Method name = eventType.getMethod("getName");
        Object instance = flightRecorder.getMethod("getFlightRecorder").invoke(null);
        boolean supported = false;
        for (Object type : (List<?>) flightRecorder.getMethod("getEventTypes").invoke(instance)) {
            if ("jdk.ObjectAllocationSample".equals(name.invoke(type))) {
                supported = true;
                break;
            }
        }
        if (!supported) throw new UnsupportedOperationException("JFR allocation sampling unavailable");

        recording = recordingClass.getConstructor().newInstance();
        try {
            recordingClass.getMethod("setName", String.class).invoke(recording, "Turbo-NH allocations");
            recordingClass.getMethod("setToDisk", boolean.class).invoke(recording, true);
            recordingClass.getMethod("setMaxSize", long.class).invoke(recording, 32L * 1024 * 1024);
            Object settings = recordingClass.getMethod("enable", String.class)
                .invoke(recording, "jdk.ObjectAllocationSample");
            Class<?> settingClass = Class.forName("jdk.jfr.EventSettings");
            settingClass.getMethod("withStackTrace").invoke(settings);
            settingClass.getMethod("with", String.class, String.class).invoke(settings, "throttle", "300/s");
            recordingClass.getMethod("start").invoke(recording);
            startedAt = System.nanoTime();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            close();
            throw ex;
        }
    }

    List<String> result() {
        return result;
    }

    synchronized void finish(boolean analyze) {
        if (!analyze) cancelled = true;
        if (finishing) return;
        finishing = true;
        Thread worker = new Thread(() -> {
            List<String> output = new ArrayList<>();
            Path dump = null;
            try {
                recordingClass.getMethod("stop").invoke(recording);
                double seconds = Math.max(0.001, (System.nanoTime() - startedAt) / 1.0e9);
                if (!cancelled) {
                    dump = Files.createTempFile("turbonh-alloc-", ".jfr");
                    recordingClass.getMethod("dump", Path.class).invoke(recording, dump);
                    read(dump, output, seconds);
                }
            } catch (Exception | LinkageError ex) {
                output.add("Falha ao ler amostras JFR (" + ex.getClass().getSimpleName() + ").");
            } finally {
                close();
                if (dump != null) {
                    try {
                        Files.deleteIfExists(dump);
                    } catch (Exception ignored) {
                        dump.toFile().deleteOnExit();
                    }
                }
                result = output;
            }
        }, "Turbo-NH allocation report");
        worker.setDaemon(true);
        worker.start();
    }

    private void close() {
        try {
            recordingClass.getMethod("close").invoke(recording);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    private void read(Path file, List<String> report, double seconds) throws Exception {
        Class<?> fileClass = Class.forName("jdk.jfr.consumer.RecordingFile");
        Class<?> eventClass = Class.forName("jdk.jfr.consumer.RecordedEvent");
        Class<?> objectClass = Class.forName("jdk.jfr.consumer.RecordedObject");
        Class<?> stackClass = Class.forName("jdk.jfr.consumer.RecordedStackTrace");
        Class<?> frameClass = Class.forName("jdk.jfr.consumer.RecordedFrame");
        Class<?> methodClass = Class.forName("jdk.jfr.consumer.RecordedMethod");
        Class<?> classClass = Class.forName("jdk.jfr.consumer.RecordedClass");
        Class<?> threadClass = Class.forName("jdk.jfr.consumer.RecordedThread");
        Class<?> eventTypeClass = Class.forName("jdk.jfr.EventType");

        Method hasMore = fileClass.getMethod("hasMoreEvents");
        Method readEvent = fileClass.getMethod("readEvent");
        Method eventType = eventClass.getMethod("getEventType");
        Method typeName = eventTypeClass.getMethod("getName");
        Method eventThread = eventClass.getMethod("getThread");
        Method javaId = threadClass.getMethod("getJavaThreadId");
        Method weight = objectClass.getMethod("getLong", String.class);
        Method stackTrace = eventClass.getMethod("getStackTrace");
        Method frames = stackClass.getMethod("getFrames");
        Method frameMethod = frameClass.getMethod("getMethod");
        Method methodType = methodClass.getMethod("getType");
        Method methodName = methodClass.getMethod("getName");
        Method className = classClass.getMethod("getName");

        long[] selected = new long[OWNERS.length];
        Map<String, Long> sites = new HashMap<>();
        long total = 0;
        int samples = 0;
        Object input = fileClass.getConstructor(Path.class).newInstance(file);
        try {
            while (!cancelled && Boolean.TRUE.equals(hasMore.invoke(input))) {
                Object event = readEvent.invoke(input);
                if (!"jdk.ObjectAllocationSample".equals(typeName.invoke(eventType.invoke(event)))) continue;
                Object thread = eventThread.invoke(event);
                if (thread == null || ((Number) javaId.invoke(thread)).longValue() != threadId) continue;
                long bytes = ((Number) weight.invoke(event, "weight")).longValue();
                if (bytes <= 0) continue;
                samples++;
                total += bytes;
                Object stack = stackTrace.invoke(event);
                if (stack == null) continue;
                int found = 0;
                boolean siteAdded = false;
                for (Object frame : (List<?>) frames.invoke(stack)) {
                    Object method = frameMethod.invoke(frame);
                    if (method == null) continue;
                    String owner = (String) className.invoke(methodType.invoke(method));
                    String name = (String) methodName.invoke(method);
                    for (int i = 0; i < OWNERS.length; i++) {
                        if ((found & (1 << i)) == 0 && OWNERS[i].equals(owner)
                            && (SRG[i].equals(name) || MCP[i].equals(name))) {
                            found |= 1 << i;
                            selected[i] += bytes;
                        }
                    }
                    if (!siteAdded) {
                        String site = owner + "." + name;
                        if (sites.containsKey(site) || sites.size() < 4096) sites.merge(site, bytes, Long::sum);
                        siteAdded = true;
                    }
                }
            }
        } finally {
            fileClass.getMethod("close").invoke(input);
        }
        if (cancelled) return;
        report.add("JFR: " + samples + " amostras de alocação da Server thread.");
        if (total <= 0) {
            report.add("Nenhuma amostra de alocação disponível no intervalo.");
            return;
        }
        report.add("Métodos selecionados (peso inclusivo estimado; podem sobrepor):");
        for (int i = 0; i < OWNERS.length; i++) {
            report.add(line(OWNERS[i] + "." + MCP[i], selected[i], total, seconds));
        }
        report.add("Principais locais de alocação amostrados:");
        final long denominator = total;
        sites.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(5).forEach(entry -> report.add(line(entry.getKey(), entry.getValue(), denominator, seconds)));
    }

    private static String line(String method, long bytes, long total, double seconds) {
        int start = method.lastIndexOf('.', method.lastIndexOf('.') - 1) + 1;
        return String.format(Locale.ROOT, "%s: ~%.2f MiB/s (%.1f%%)", method.substring(start),
            bytes / (1048576.0 * seconds), bytes * 100.0 / total);
    }
}
