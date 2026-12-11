package net.gazeplay.app;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Changed v1 keys of the settings screen. Each field gives its value as v1 keys (a language sets
 * {@code LANGUAGE} and {@code COUNTRY}); {@link #snapshot()} records the values shown when the screen opens,
 * and only fields whose value differs afterwards are written: a value the screen merely displays (rounded,
 * clamped to the control's range) never changes the file.
 */
final class SettingsForm {

    private final List<Supplier<Map<String, String>>> fields = new ArrayList<>();
    private final List<Map<String, String>> initial = new ArrayList<>();

    /** Adds a field; {@code value} gives its current value as v1 keys (empty: nothing to write). */
    void track(Supplier<Map<String, String>> value) {
        fields.add(value);
    }

    /** Records the values shown, once every field is built. */
    void snapshot() {
        initial.clear();
        fields.forEach(field -> initial.add(Map.copyOf(field.get())));
    }

    /** The v1 keys of the fields changed since {@link #snapshot()}. */
    Map<String, String> changes() {
        Map<String, String> changes = new LinkedHashMap<>();
        for (int i = 0; i < fields.size(); i++) {
            Map<String, String> value = fields.get(i).get();
            if (!value.equals(initial.get(i))) {
                changes.putAll(value);
            }
        }
        return changes;
    }
}
