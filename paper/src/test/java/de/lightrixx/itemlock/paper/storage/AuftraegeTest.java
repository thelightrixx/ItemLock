package de.lightrixx.itemlock.paper.storage;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AuftraegeTest {
    @Test void fehlerSchliesstFutureAbUndBlockiertNachfolgerNicht() throws Exception {
        try (var auftraege = new Auftraege()) {
            var fehler = auftraege.ausfuehren(() -> { throw new IOException("Speicherfehler"); });
            var danach = auftraege.ausfuehren(() -> 42);
            assertInstanceOf(IOException.class, assertThrows(ExecutionException.class, () -> fehler.get(5, TimeUnit.SECONDS)).getCause());
            assertEquals(42, danach.get(5, TimeUnit.SECONDS));
        }
    }
    @Test void ueberlastungWirdAbgewiesenUndAlleAngenommenenAuftraegeBeendet() throws Exception {
        var startet = new CountDownLatch(1);
        var weiter = new CountDownLatch(1);
        var auftraege = new Auftraege();
        var angenommen = new ArrayList<CompletableFuture<Integer>>();
        try {
            angenommen.add(auftraege.ausfuehren(() -> { startet.countDown(); if (!weiter.await(5, TimeUnit.SECONDS)) throw new IOException("Zeitüberschreitung"); return 0; }));
            assertTrue(startet.await(5, TimeUnit.SECONDS));
            for (int i = 1; i <= 32; i++) { int zahl = i; angenommen.add(auftraege.ausfuehren(() -> zahl)); }
            var abgewiesen = auftraege.ausfuehren(() -> 33);
            assertInstanceOf(RejectedExecutionException.class, assertThrows(CompletionException.class, abgewiesen::join).getCause());
        } finally { weiter.countDown(); auftraege.close(); }
        for (int i = 0; i < angenommen.size(); i++) assertEquals(i, angenommen.get(i).join());
        assertTrue(auftraege.ausfuehren(() -> 1).isCompletedExceptionally());
    }
}
