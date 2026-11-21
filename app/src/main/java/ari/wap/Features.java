package ari.wap;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;

// shared by the hook, the settings page and the feature screen
final class Features {
    static final String MODULE_PKG = "ari.wap";
    static final String ACTION_LOG = "ari.wap.LOG";
    static final String ACTION_FEATURES = "ari.wap.FEATURES";

    // remote prefs keys
    // discovered: NAME:index:persists,...   (persists is 1 or 0)
    // enabled: NAME,...
    static final String KEY_DISCOVERED = "features_discovered";
    static final String KEY_ENABLED = "features_enabled";
    static final String KEY_DEFAULT = "features_default";

    static final String DEF_ENABLED = "APP_THEMES,APP_ICONS,RINGTONES,STICKERS";

    static final class Entry {
        final String name;
        final int index;
        final boolean persists;

        Entry(String name, int index, boolean persists) {
            this.name = name;
            this.index = index;
            this.persists = persists;
        }

        String encode() {
            return name + ":" + index + ":" + (persists ? 1 : 0);
        }
    }

    static LinkedHashMap<String, Entry> parseDiscovered(String raw) {
        LinkedHashMap<String, Entry> out = new LinkedHashMap<>();
        if (raw == null) return out;
        for (String part : raw.split(",")) {
            String[] f = part.trim().split(":");
            String name = f[0].trim();
            if (name.isEmpty()) continue;
            int index = -1;
            boolean persists = false;
            if (f.length > 1) {
                try {
                    index = Integer.parseInt(f[1].trim());
                } catch (NumberFormatException ignored) {
                    // keep -1
                }
            }
            if (f.length > 2) {
                String v = f[2].trim();
                persists = v.equals("1") || v.equalsIgnoreCase("true");
            }
            out.put(name, new Entry(name, index, persists));
        }
        return out;
    }

    static String encodeDiscovered(Collection<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.encode());
        }
        return sb.toString();
    }

    static LinkedHashSet<String> parseNames(String raw) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (raw == null) return out;
        for (String part : raw.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    static String encodeNames(Collection<String> names) {
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (sb.length() > 0) sb.append(',');
            sb.append(n);
        }
        return sb.toString();
    }
}
