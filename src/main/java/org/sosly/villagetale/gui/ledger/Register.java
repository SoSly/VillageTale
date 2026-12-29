package org.sosly.villagetale.gui.ledger;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class Register {
    static final int CAPACITY = 10;
    private int column;
    private boolean descending;
    private String query = "";
    private boolean attention;
    private int page;

    private final int numericColumn;

    Register() {
        this(-1);
    }

    Register(int numericColumn) {
        this.numericColumn = numericColumn;
    }

    record Row<T>(T id, List<String> columns, boolean needsAttention) {}

    record Results<T>(List<Row<T>> rows, int total, int page, int pages) {}

    String query() {
        return query;
    }

    void search(String value) {
        query = value;
        page = 0;
    }

    void sort(int index) {
        descending = index == column && !descending;
        column = index;
        page = 0;
    }

    int direction(int index) {
        if (index != column) {
            return 0;
        }
        return descending ? -1 : 1;
    }

    boolean attention() {
        return attention;
    }

    void toggleAttention() {
        attention = !attention;
        page = 0;
    }

    void turn(int index) {
        page = index;
    }

    <T extends Comparable<T>> Results<T> select(List<Row<T>> source) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        Comparator<Row<T>> order = column == numericColumn
                ? Comparator.comparingInt(row -> number(row.columns().get(column)))
                : Comparator.comparing(row -> row.columns().get(column), String.CASE_INSENSITIVE_ORDER);
        List<Row<T>> matches = source.stream()
                .filter(row -> !attention || row.needsAttention())
                .filter(row -> term.isEmpty() || row.columns().stream().anyMatch(text -> text.toLowerCase(Locale.ROOT).contains(term)))
                .sorted((descending ? order.reversed() : order)
                        .thenComparing(row -> row.columns().get(0), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Row::id)).toList();
        int pages = Math.max(1, (matches.size() + CAPACITY - 1) / CAPACITY);
        page = Math.max(0, Math.min(page, pages - 1));
        int start = page * CAPACITY;
        return new Results<>(matches.subList(start, Math.min(start + CAPACITY, matches.size())), matches.size(), page, pages);
    }

    private static int number(String text) {
        return text.isEmpty() ? -1 : Integer.parseInt(text);
    }
}
