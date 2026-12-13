package io.newmanventures.forma.prototype;

import java.text.Normalizer;
import java.util.Locale;

final class SearchOrder {
    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").trim().toLowerCase(Locale.ROOT);
    }

    static int rank(String query, String label, String id) {
        if (query.isEmpty() || label.equals(query)) return 0;
        if (label.startsWith(query)) return 1;
        if (label.contains(query)) return 2;
        if (id.contains(query)) return 3;
        return -1;
    }
}
