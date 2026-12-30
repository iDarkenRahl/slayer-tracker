package com.slayertracker;

import java.util.*;

/** Mutated only on the client thread. */
final class Ledger {
    static final int VERSION = 1;
    static final int HISTORY_LIMIT = 100;
    static final int WINDOW = 3;

    static final class Stats {
        long assigned, completed, skipped, xp, points, kills;
        Map<String, Long> monsters = new TreeMap<>();

        void kill(String name) {
            kills = Math.incrementExact(kills);
            monsters.merge(name, 1L, Math::addExact);
        }

        Stats copy() {
            Stats copy = new Stats();
            copy.assigned = assigned;
            copy.completed = completed;
            copy.skipped = skipped;
            copy.xp = xp;
            copy.points = points;
            copy.kills = kills;
            copy.monsters.putAll(monsters);
            return copy;
        }

        void validate() {
            if (monsters == null || assigned < 0 || completed < 0 || skipped < 0 || xp < 0 || points < 0 || kills < 0)
                throw new IllegalArgumentException("Invalid task statistics");
            long sum = 0;
            for (Map.Entry<String, Long> entry : monsters.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank() || entry.getValue() == null || entry.getValue() < 0)
                    throw new IllegalArgumentException("Invalid kills");
                sum = Math.addExact(sum, entry.getValue());
            }
            if (sum != kills) throw new IllegalArgumentException("Kill total mismatch");
        }
    }

    static final class Record {
        String task, result;
        long kills, xp, points;

        Record() {}
        Record(String task, String result, Stats delta) {
            this.task = task;
            this.result = result;
            update(delta);
        }

        void update(Stats delta) {
            kills = delta.kills;
            xp = delta.xp;
            points = delta.points;
        }

        Record copy() {
            Record copy = new Record();
            copy.task = task;
            copy.result = result;
            copy.kills = kills;
            copy.xp = xp;
            copy.points = points;
            return copy;
        }
    }

    static final class Progress {
        String key, name;
        Stats stats;

        Progress(Sample sample, Stats stats) {
            key = sample.key;
            name = sample.name;
            this.stats = stats;
        }
    }

    static final class Data {
        int version = VERSION;
        long earned, spent, completed, unassignedCompleted;
        Map<String, Stats> tasks = new TreeMap<>();
        List<Record> history = new ArrayList<>();
        Progress current, pending;

        Stats stats(String name) { return tasks.computeIfAbsent(name, k -> new Stats()); }

        // Preserve legacy skip records. No new ones are created.
        boolean trimHistory() {
            if (history.size() <= HISTORY_LIMIT) return false;
            int count = 0;
            for (int i = history.size() - 1; i >= 0; i--) {
                if ("Completed".equals(history.get(i).result) && ++count == HISTORY_LIMIT) {
                    return history.subList(0, i).removeIf(r -> "Completed".equals(r.result));
                }
            }
            return false;
        }

        Data sidebarCopy() {
            Data copy = new Data();
            copy.earned = earned;
            copy.spent = spent;
            copy.completed = completed;
            copy.unassignedCompleted = unassignedCompleted;
            tasks.forEach((name, stats) -> copy.tasks.put(name, stats.copy()));
            for (Record record : history) {
                if ("Completed".equals(record.result)) copy.history.add(record.copy());
            }
            return copy;
        }

        void validate() {
            if (version != VERSION || earned < 0 || spent < 0 || completed < 0 || unassignedCompleted < 0
                || tasks == null || history == null)
                throw new IllegalArgumentException("Invalid ledger");

            long total = unassignedCompleted;
            long rewards = 0;
            for (Map.Entry<String, Stats> entry : tasks.entrySet()) {
                Stats stats = entry.getValue();
                if (entry.getKey() == null || entry.getKey().isBlank() || stats == null)
                    throw new IllegalArgumentException("Invalid task");
                stats.validate();
                total = Math.addExact(total, stats.completed);
                rewards = Math.addExact(rewards, stats.points);
            }
            if (total != completed || rewards > earned)
                throw new IllegalArgumentException("Inconsistent task totals");

            Map<String, Stats> seen = new HashMap<>();
            for (Record record : history) {
                if (record == null || record.task == null || record.task.isBlank()
                    || (!"Completed".equals(record.result) && !"Skipped".equals(record.result))
                    || record.kills < 0 || record.xp < 0 || record.points < 0)
                    throw new IllegalArgumentException("Invalid history");
                if ("Completed".equals(record.result)) {
                    Stats stats = tasks.get(record.task);
                    Stats subtotal = seen.computeIfAbsent(record.task, k -> new Stats());
                    subtotal.completed++;
                    subtotal.kills = Math.addExact(subtotal.kills, record.kills);
                    subtotal.xp = Math.addExact(subtotal.xp, record.xp);
                    subtotal.points = Math.addExact(subtotal.points, record.points);
                    if (stats == null || subtotal.completed > stats.completed || subtotal.kills > stats.kills
                        || subtotal.xp > stats.xp || subtotal.points > stats.points)
                        throw new IllegalArgumentException("History exceeds task totals");
                }
            }
            validateProgress(current);
            validateProgress(pending);
        }

        private void validateProgress(Progress p) {
            if (p == null) return;
            if (p.key == null || p.key.isBlank() || p.name == null || p.name.isBlank() || p.stats == null)
                throw new IllegalArgumentException("Invalid task progress");
            p.stats.validate();
        }
    }

    static final class Sample {
        private static final int KRYSTILIA = 7, MORTIMER = 10;
        final String key, name;
        final int remaining, total, points, xp, normal, wild, mortimer, master;

        Sample(String key, String name, int remaining, int total, int points, int xp, int normal, int wild, int mortimer) {
            this(key, name, remaining, total, points, xp, normal, wild, mortimer, 0);
        }

        Sample(String key, String name, int remaining, int total, int points, int xp, int normal, int wild, int mortimer, int master) {
            this.key = remaining > 0 ? key : "";
            this.name = remaining > 0 ? name : "";
            this.remaining = remaining;
            this.total = total;
            this.points = points;
            this.xp = xp;
            this.normal = normal;
            this.wild = wild;
            this.mortimer = mortimer;
            this.master = master;
        }

        boolean active() { return remaining > 0 && !name.isBlank(); }
        int streak() { return master == KRYSTILIA ? wild : master == MORTIMER ? mortimer : normal; }
        boolean sameTask(Sample other) {
            return active() && other.active() && key.equals(other.key) && name.equals(other.name);
        }

        boolean startsAnotherTask(Sample old) {
            return active() && (!sameTask(old) || remaining > old.remaining);
        }

        int completionsSince(Sample old) {
            return Math.max(0, normal - old.normal) + Math.max(0, wild - old.wild) + Math.max(0, mortimer - old.mortimer);
        }
    }

    // Keep the last task briefly so a late reward, XP drop or death can amend the
    // same record. Never resume this inference across profiles or data gaps.
    private static final class Ending {
        final Sample task;
        final Stats stats;
        final long tick;
        Record record;
        int reward;
        long waitingXp;
        boolean xpApplied;
        boolean killApplied;

        Ending(Sample task, Stats stats, long tick) {
            this.task = task;
            this.stats = stats;
            this.tick = tick;
        }
    }

    final Data data;
    Sample previous;
    Stats active = new Stats();
    private Ending ending;
    private long tick;
    private int earlyReward;
    private long rewardTick;

    Ledger(Data data) { this.data = data; }

    boolean baseline(Sample s) {
        boolean changed = data.pending != null;
        data.pending = null;
        earlyReward = 0;
        ending = null;
        Progress saved = data.current;
        if (saved != null && (!s.active() || !saved.key.equals(s.key) || !saved.name.equals(s.name))) {
            saved = null;
            changed = true;
        }
        previous = s;
        active = saved == null ? new Stats() : saved.stats;
        if (s.active() && saved == null) {
            data.current = new Progress(s, active);
            changed = true;
        } else {
            data.current = saved;
        }
        return changed;
    }

    Sample evidenceTask() {
        if (ending != null) return ending.killApplied ? null : ending.task;
        return previous != null && previous.active() ? previous : null;
    }

    private void addKills(String name, Stats stats, List<String> candidates) {
        for (String monster : candidates) {
            data.stats(name).kill(monster);
            stats.kill(monster);
        }
    }

    private void addXp(String name, Stats stats, long xp) {
        Stats total = data.stats(name);
        total.xp = Math.addExact(total.xp, xp);
        stats.xp = Math.addExact(stats.xp, xp);
    }

    private boolean reconcile(int completions, int points, long xp, List<String> candidates) {
        Ending end = ending;
        boolean changed = false;
        if (!end.killApplied && !candidates.isEmpty()) {
            addKills(end.task.name, end.stats, candidates);
            end.killApplied = true;
            changed = true;
        }
        // XP can precede the death event. Hold one drop without applying it
        // until a matching death or a new completion confirms it.
        if (!end.xpApplied && end.waitingXp == 0 && xp > 0) end.waitingXp = xp;
        if (end.record == null && completions == 1) {
            data.stats(end.task.name).completed++;
            end.record = new Record(end.task.name, "Completed", end.stats);
            data.history.add(end.record);
            data.trimHistory();
            data.pending = null;
            changed = true;
        }
        // A task disappearing alone can mean a cancellation.
        if (end.waitingXp > 0 && (end.killApplied || completions == 1)) {
            addXp(end.task.name, end.stats, end.waitingXp);
            end.xpApplied = true;
            end.waitingXp = 0;
            changed = true;
        }
        if (points > 0 && end.reward == 0) end.reward = points;
        if (end.record != null) {
            if (end.reward > 0 && end.stats.points == 0) {
                end.stats.points = end.reward;
                data.stats(end.task.name).points += end.reward;
                changed = true;
            }
            if (changed) end.record.update(end.stats);
        }
        return changed;
    }

    boolean update(Sample now, List<String> candidates) {
        if (previous == null) return baseline(now);
        tick++;
        Sample old = previous;
        int points = now.points - old.points;
        long xp = Math.max(0L, (long) now.xp - old.xp);
        int completions = now.completionsSince(old);
        boolean changed = points != 0 || completions != 0;
        if (points > 0) data.earned = Math.addExact(data.earned, points);
        if (points < 0) data.spent = Math.subtractExact(data.spent, points);
        data.completed = Math.addExact(data.completed, completions);

        // The streak can advance before the last remaining count disappears.
        // Do not start a second ending for that same task on the following tick.
        boolean newTask = now.startsAnotherTask(old);
        if (ending != null && (tick - ending.tick >= WINDOW || newTask
            || (ending.record != null && completions > 0))) {
            changed |= data.pending != null;
            ending = null;
            data.pending = null;
        }
        if (tick - rewardTick >= WINDOW || points < 0) earlyReward = 0;

        boolean transition = ending == null && old.active() && (!old.sameTask(now) || completions > 0);
        if (transition) {
            ending = new Ending(old, active, tick);
            if (points == 0) ending.reward = earlyReward;
            earlyReward = 0;
            active = new Stats();
            changed = true;
        } else if (ending == null && old.active()) {
            if (points > 0) {
                earlyReward = points;
                rewardTick = tick;
            }
            addKills(old.name, active, candidates);
            changed |= !candidates.isEmpty();
            // A credit decrease supports XP even for ambiguous multi-kills.
            // Credits alone never add individual deaths.
            if (xp > 0 && (now.remaining < old.remaining || !candidates.isEmpty())) {
                addXp(old.name, active, xp);
                changed = true;
            }
        }

        if (ending != null) {
            changed |= reconcile(completions, points, xp, candidates);
            if (completions == 1) completions = 0;
            if (newTask || completions > 0) ending = null;
            data.pending = ending != null && ending.record == null ? new Progress(ending.task, ending.stats) : null;
        }
        data.unassignedCompleted = Math.addExact(data.unassignedCompleted, completions);
        if (now.active() && (!old.active() || transition)) {
            data.stats(now.name);
            changed = true;
        }
        data.current = now.active() ? new Progress(now, active) : null;
        previous = now;
        return changed;
    }
}
