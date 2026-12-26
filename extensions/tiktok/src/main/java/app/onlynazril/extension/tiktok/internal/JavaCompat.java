package app.onlynazril.extension.tiktok.internal;

import java.util.List;

import app.onlynazril.extension.tiktok.settings.FeedSearchSettings;

/** Java-only helpers so the extension never links Kotlin stdlib helpers. */
public final class JavaCompat {
    private JavaCompat() {}

    public static boolean containsText(String value, String needle) {
        return value != null && needle != null && value.contains(needle);
    }

    public static boolean startsWith(String value, String prefix) {
        return value != null && prefix != null && value.startsWith(prefix);
    }

    public static String substring(String value, int start, int end) {
        return value == null ? null : value.substring(start, end);
    }

    public static int listSize(Object list) {
        return list instanceof List ? ((List<?>) list).size() : 0;
    }

    public static Object listItem(Object list, int index) {
        return list instanceof List ? ((List<?>) list).get(index) : null;
    }

    @SuppressWarnings("unchecked")
    public static void addAt(Object list, int index, Object item) {
        if (list instanceof List) ((List<Object>) list).add(index, item);
    }

    @SuppressWarnings("unchecked")
    public static void removeAt(Object list, int index) {
        if (list instanceof List) ((List<Object>) list).remove(index);
    }

    public static Boolean forceLiveSplash(Boolean appValue) {
        return FeedSearchSettings.isAppStartupEnabled() ? Boolean.FALSE : appValue;
    }

    public static Integer forceSplashFirstShow(Integer appValue) {
        return FeedSearchSettings.isAppStartupEnabled() ? Integer.valueOf(0) : appValue;
    }
}
