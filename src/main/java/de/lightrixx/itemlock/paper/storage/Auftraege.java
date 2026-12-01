package de.lightrixx.itemlock.paper.storage;

import java.util.concurrent.*;

public final class Auftraege implements AutoCloseable {
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(32), r -> { var thread = new Thread(r, "ItemLock-Speicher"); thread.setDaemon(true); return thread; });

    public <T> CompletableFuture<T> ausfuehren(Callable<T> auftrag) {
        var ergebnis = new CompletableFuture<T>();
        try {
            executor.execute(() -> {
                try { ergebnis.complete(auftrag.call()); }
                // Auch ein Error muss den Auftrag abschließen, sonst wartet der Aufrufer für immer auf eine Antwort.
                catch (Throwable e) { ergebnis.completeExceptionally(e); }
            });
        } catch (RejectedExecutionException e) { ergebnis.completeExceptionally(e); }
        return ergebnis;
    }

    public int wartend() { return executor.getQueue().size(); }

    @Override public void close() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(15, TimeUnit.SECONDS)) throw new IllegalStateException("ItemLock-Speicheraufträge sind nach 15 Sekunden noch aktiv.");
    }
}
