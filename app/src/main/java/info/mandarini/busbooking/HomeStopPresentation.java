package info.mandarini.busbooking;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Regole di presentazione indipendenti dal framework Android, verificabili con test JVM. */
final class HomeStopPresentation {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[\\p{P}\\p{Z}\\s]+");

    enum ActionMode { STACKED, TWO_ROWS, THREE_COLUMNS }

    private HomeStopPresentation() { }

    static ActionMode actionMode(float contentWidthDp, float fontScale) {
        float effectiveWidth = contentWidthDp / Math.max(1f, fontScale);
        if (effectiveWidth >= 440f) {
            return ActionMode.THREE_COLUMNS;
        }
        if (effectiveWidth >= 320f) {
            return ActionMode.TWO_ROWS;
        }
        return ActionMode.STACKED;
    }

    static boolean useScrollingActions(int availableHeight, int actionsHeight, int minScrollHeight) {
        return availableHeight - actionsHeight < minScrollHeight;
    }

    static boolean matches(String query, String code, String name, String alias) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        String haystack = normalize(value(code) + " " + value(name) + " " + value(alias));
        for (String token : normalizedQuery.split(" ")) {
            if (!haystack.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private static String normalize(String text) {
        String decomposed = Normalizer.normalize(value(text), Normalizer.Form.NFD);
        String withoutMarks = MARKS.matcher(decomposed).replaceAll("");
        return SEPARATORS.matcher(withoutMarks.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }

    static boolean validCoordinates(double latitude, double longitude) {
        // I confronti escludono anche NaN e infinito.
        return latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    }
}
