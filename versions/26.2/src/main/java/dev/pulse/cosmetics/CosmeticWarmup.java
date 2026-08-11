package dev.pulse.cosmetics;

import dev.pulse.cosmetics.pulserender.PulseSourceModelLoader;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Parses selected geometry before the first world frame without touching Minecraft's render thread. */
public final class CosmeticWarmup {
    private static final Set<Integer> QUEUED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "pulse-cosmetic-model-warmup");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    public static void warmLocalSelections() {
        for (CosmeticCategory category : new CosmeticCategory[]{
                CosmeticCategory.WINGS, CosmeticCategory.HAT,
                CosmeticCategory.BODYWEAR, CosmeticCategory.PET}) {
            warm(CosmeticSelection.getEntry(category));
        }
    }

    public static void warm(CosmeticEntry entry) {
        if (entry == null || entry.kind() != CosmeticKind.GEOMETRY || !QUEUED.add(entry.id())) return;
        WORKER.execute(() -> PulseSourceModelLoader.preload(entry));
    }

    private CosmeticWarmup() { }
}
