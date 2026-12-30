package com.slayertracker;

import java.util.*;

/** A corroborating interval cannot identify multiple deaths. */
final class KillEvidence {
    private long tick;
    private final Map<Object, Long> damaged = new IdentityHashMap<>();
    private final List<Candidate> candidates = new ArrayList<>();
    private boolean ambiguous;
    private Ledger.Sample ending;
    private long endTick;
    private boolean corroborated;

    private static final class Candidate {
        final String name, task;
        final long tick;

        Candidate(String name, String task, long tick) {
            this.name = name;
            this.task = task;
            this.tick = tick;
        }
    }

    void damage(Object npc) { damaged.put(npc, tick); }
    void despawn(Object npc) { damaged.remove(npc); }

    void death(Object npc, String name, String task) {
        Long hit = damaged.remove(npc);
        if (hit != null && tick - hit <= Ledger.WINDOW) {
            candidates.add(new Candidate(name, task, tick));
            if (candidates.size() > 1) ambiguous = true;
        }
    }

    void clear() {
        damaged.clear();
        candidates.clear();
        ambiguous = false;
        ending = null;
        corroborated = false;
    }

    List<String> sample(Ledger.Sample old, Ledger.Sample now) {
        tick++;
        if (old == null || (!old.active() && ending == null)) {
            clear();
            return Collections.emptyList();
        }
        boolean completion = now.completionsSince(old) == 1;
        if (ending != null && (tick - endTick >= Ledger.WINDOW || now.startsAnotherTask(old))) {
            clear();
            return Collections.emptyList();
        }
        if (ending == null && old.active() && (!now.active() || completion)) {
            ending = old;
            endTick = tick;
        }
        Ledger.Sample task = old.active() ? old : ending;
        damaged.values().removeIf(t -> tick - t > Ledger.WINDOW);
        candidates.removeIf(c -> tick - c.tick > Ledger.WINDOW || !c.task.equals(task.key));
        if (candidates.isEmpty()) ambiguous = false;

        boolean same = old.sameTask(now);
        boolean evidence = now.xp > old.xp || (same && now.remaining < old.remaining) || completion;
        if (ending != null) corroborated |= evidence;

        List<String> result = Collections.emptyList();
        if ((evidence || corroborated) && !candidates.isEmpty()) {
            if (!ambiguous && candidates.size() == 1) result = Collections.singletonList(candidates.get(0).name);
            candidates.clear();
            ambiguous = false;
            if (ending != null) clear();
        }
        if (now.active() && (!same || (completion && now.startsAnotherTask(old)))) clear();
        return result;
    }
}
