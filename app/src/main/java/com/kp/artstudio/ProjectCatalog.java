package com.kp.artstudio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class ProjectCatalog {
    static List<Integer> matches(String[] names, String query, boolean alphabetical) {
        String keyword = query.trim().toLowerCase(Locale.ROOT);
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            if (names[i].toLowerCase(Locale.ROOT).contains(keyword)) indices.add(i);
        }
        if (alphabetical) {
            java.text.Collator collation = java.text.Collator.getInstance();
            indices.sort(Comparator.comparing(index -> names[index], collation));
        }
        return indices;
    }

    private ProjectCatalog() {}
}
