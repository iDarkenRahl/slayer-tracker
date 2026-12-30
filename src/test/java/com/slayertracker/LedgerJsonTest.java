package com.slayertracker;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LedgerJsonTest {
    private final Gson gson = new Gson();
    private final String empty = gson.toJson(new Ledger.Data());

    private void reject(String json) {
        assertThrows(RuntimeException.class, () -> SlayerTrackerPlugin.decode(json, gson), json);
    }

    @Test void duplicateKeysAreRejectedBeforeGsonCanReplaceThem() {
        reject(empty.replace("\"earned\":0", "\"earned\":0,\"earned\":123"));
        Ledger.Data data = new Ledger.Data();
        data.stats("bears").kill("bear");
        reject(gson.toJson(data).replace("\"bear\":1", "\"bear\":99,\"bear\":1"));
    }

    @Test void countersMustBeIntegersInRange() {
        for (String bad : new String[]{"1.5", "\"2\"", "null", "true", "-1", "9223372036854775808"})
            reject(empty.replace("\"earned\":0", "\"earned\":" + bad));
        reject(empty.replace("\"version\":1", "\"version\":4294967297"));
        reject(empty + "{}");
        Ledger.Data data = new Ledger.Data();
        data.stats("bears").kill("bear");
        reject(gson.toJson(data).replace("\"bear\":1", "\"bear\":1.5"));
        reject(gson.toJson(data).replace("\"xp\":0", "\"xp\":1.5"));
    }

    @Test void completionTotalsIncludeUnassignedAndRejectInconsistencies() {
        Ledger.Data data = new Ledger.Data();
        data.completed = 5;
        reject(gson.toJson(data));
        data.unassignedCompleted = 3;
        data.stats("bears").completed = 2;
        assertDoesNotThrow(() -> SlayerTrackerPlugin.decode(gson.toJson(data), gson));
        data.unassignedCompleted++;
        reject(gson.toJson(data));
    }

    @Test void historyCannotClaimMoreCompletedTasksThanRecorded() {
        Ledger.Data data = new Ledger.Data();
        data.stats("bears");
        data.history.add(new Ledger.Record("bears", "Completed", new Ledger.Stats()));
        reject(gson.toJson(data));
    }

    @Test void combinedHistoryCannotExceedRecordedXp() {
        Ledger.Data data = new Ledger.Data();
        data.completed = data.stats("bears").completed = 2;
        data.stats("bears").xp = 100;
        Ledger.Stats task = new Ledger.Stats();
        task.xp = 75;
        data.history.add(new Ledger.Record("bears", "Completed", task));
        data.history.add(new Ledger.Record("bears", "Completed", task));
        reject(gson.toJson(data));
    }

    @Test void existingLongHistoryIsValidatedBeforeTrimmingAndLegacySkipsSurvive() {
        Ledger.Data data = new Ledger.Data();
        Ledger.Stats stats = data.stats("bears");
        stats.skipped = 1;
        data.history.add(new Ledger.Record("bears", "Skipped", new Ledger.Stats()));
        for (int i = 0; i < 250; i++) {
            data.completed++;
            stats.completed++;
            data.history.add(new Ledger.Record("bears", "Completed", new Ledger.Stats()));
        }
        String original = gson.toJson(data);
        Ledger.Data loaded = SlayerTrackerPlugin.decode(original, gson);
        assertEquals(251, loaded.history.size());
        assertTrue(loaded.trimHistory());
        assertFalse(loaded.trimHistory());
        assertEquals(101, loaded.history.size());
        assertEquals("Skipped", loaded.history.get(0).result);
        assertEquals(100, loaded.sidebarCopy().history.size());
        assertEquals(250, SlayerTrackerPlugin.decode(gson.toJson(loaded), gson).completed);
        assertEquals(251, SlayerTrackerPlugin.decode(original, gson).history.size());
    }
}
