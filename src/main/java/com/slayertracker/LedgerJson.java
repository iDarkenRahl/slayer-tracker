package com.slayertracker;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.Map;

final class LedgerJson {
    private LedgerJson() {}

    static Ledger.Data decode(String json, Gson gson) {
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            JsonObject root = read(reader, 0).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing data");
            counters(root, "version", "earned", "spent", "completed", "unassignedCompleted");
            if (root.get("version").getAsLong() != Ledger.VERSION)
                throw new IllegalArgumentException("Unsupported ledger version");
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("tasks").entrySet())
                stats(entry.getValue().getAsJsonObject());
            for (JsonElement value : root.getAsJsonArray("history")) {
                JsonObject record = value.getAsJsonObject();
                strings(record, "task", "result");
                counters(record, "kills", "xp", "points");
            }
            for (String key : new String[]{"current", "pending"}) {
                if (!root.has(key) || root.get(key).isJsonNull()) continue;
                JsonObject progress = root.getAsJsonObject(key);
                strings(progress, "key", "name");
                stats(progress.getAsJsonObject("stats"));
            }
            Ledger.Data data = gson.fromJson(root, Ledger.Data.class);
            data.validate();
            return data;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid ledger JSON", ex);
        }
    }

    private static void stats(JsonObject stats) {
        counters(stats, "assigned", "completed", "skipped", "xp", "points", "kills");
        for (Map.Entry<String, JsonElement> entry : stats.getAsJsonObject("monsters").entrySet())
            counter(entry.getValue());
    }

    private static void counters(JsonObject object, String... fields) {
        for (String field : fields) counter(object.get(field));
    }

    private static void counter(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected an integer counter");
    }

    private static void strings(JsonObject object, String... fields) {
        for (String field : fields) {
            JsonElement value = object.get(field);
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
                throw new IllegalArgumentException("Expected a string");
        }
    }

    // Gson's tree parser silently replaces duplicate keys, and conversion to
    // long can truncate fractions. Reject both before binding to ledger fields.
    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > 6) throw new IllegalArgumentException("Unexpected ledger nesting");
        switch (reader.peek()) {
            case BEGIN_OBJECT:
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (object.has(key)) throw new IllegalArgumentException("Duplicate ledger key");
                    object.add(key, read(reader, depth + 1));
                }
                reader.endObject();
                return object;
            case BEGIN_ARRAY:
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) array.add(read(reader, depth + 1));
                reader.endArray();
                return array;
            case NUMBER:
                return new JsonPrimitive(Long.parseLong(reader.nextString()));
            case STRING:
                return new JsonPrimitive(reader.nextString());
            case NULL:
                reader.nextNull();
                return JsonNull.INSTANCE;
            default:
                throw new IllegalArgumentException("Unexpected ledger value");
        }
    }
}
