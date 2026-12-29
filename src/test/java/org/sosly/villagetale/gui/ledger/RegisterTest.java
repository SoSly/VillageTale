package org.sosly.villagetale.gui.ledger;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.gui.ledger.Register.Row;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegisterTest {
    private final Register register = new Register();
    private final List<Row<UUID>> residents = IntStream.range(0, 101).mapToObj(i -> new Row<>(UUID.randomUUID(),
            List.of("Resident %03d".formatted(i), i % 2 == 0 ? "Farmer" : "Cook", "Oak Cottage", "Site %03d".formatted(100 - i)), i % 2 == 0)).toList();

    @Test
    void sortsAllRowsBeforePaginationAndKeepsIdentity() {
        register.sort(3);
        assertEquals(residents.get(100), register.select(residents).rows().get(0));
        register.sort(3);
        assertEquals(residents.get(0), register.select(residents).rows().get(0));
        register.turn(10);
        assertEquals(List.of(residents.get(100)), register.select(residents).rows());
    }

    @Test
    void filtersAllColumnsBeforePaginationAndPreservesTheOrigin() {
        register.search("  FaRmEr ");
        register.sort(3);
        register.turn(5);
        Register.Results<UUID> origin = register.select(residents);
        assertEquals(51, origin.total());
        assertEquals(List.of(residents.get(0)), origin.rows());
        assertEquals(origin, register.select(residents));
        assertEquals(4, register.select(residents.subList(0, 99)).page());
        register.search("Oak Cottage");
        assertEquals(101, register.select(residents).total());
        register.search("Resident 100");
        assertEquals(1, register.select(residents).total());
        register.search("site 000");
        assertEquals(List.of(residents.get(100)), register.select(residents).rows());
    }

    @Test
    void minimumSortKeepsUnsetSeparateFromZeroAndComparesNumerically() {
        Register goals = new Register(1);
        var small = new Row<>("a", List.of("Wheat", "8"), false);
        var large = new Row<>("b", List.of("Apple", "128"), false);
        var zero = new Row<>("c", List.of("Steak", "0"), false);
        var blank = new Row<>("d", List.of("Carrot", ""), false);
        var rows = List.of(small, blank, large, zero);
        goals.sort(1);
        assertEquals(List.of(blank, zero, small, large), goals.select(rows).rows());
        goals.sort(1);
        assertEquals(List.of(large, small, zero, blank), goals.select(rows).rows());
    }

    @Test
    void attentionIntersectsSearchAndEmptyResultsHaveOnePage() {
        register.toggleAttention();
        assertEquals(51, register.select(residents).total());
        register.search("cook");
        assertTrue(register.select(residents).rows().isEmpty());
        assertEquals(1, register.select(List.of()).pages());
        assertEquals(0, register.select(List.of()).page());
    }
}
