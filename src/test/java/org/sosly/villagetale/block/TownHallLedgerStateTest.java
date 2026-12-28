package org.sosly.villagetale.block;

import org.junit.jupiter.api.Test;
import org.sosly.villagetale.block.TownHallLedgerState.Action;
import org.sosly.villagetale.block.TownHallLedgerState.Input;
import org.sosly.villagetale.block.TownHallLedgerState.Transition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.sosly.villagetale.block.TownHallLedgerState.EMPTY;
import static org.sosly.villagetale.block.TownHallLedgerState.OCCUPIED;

class TownHallLedgerStateTest {
    @Test
    void emptyHallOnlyAcceptsALedger() {
        assertEquals(new Transition(Action.PLACE, OCCUPIED), EMPTY.interact(Input.LEDGER));
        assertEquals(new Transition(Action.PASS, EMPTY), EMPTY.interact(Input.EMPTY_HAND));
        assertEquals(new Transition(Action.PASS, EMPTY), EMPTY.interact(Input.SNEAK_EMPTY_HAND));
        assertEquals(new Transition(Action.PASS, EMPTY), EMPTY.interact(Input.OTHER));
    }

    @Test
    void occupiedHallOnlyEmptiesWhenTheLedgerIsRetrieved() {
        assertEquals(new Transition(Action.REJECT, OCCUPIED), OCCUPIED.interact(Input.LEDGER));
        assertEquals(new Transition(Action.OPEN, OCCUPIED), OCCUPIED.interact(Input.EMPTY_HAND));
        assertEquals(new Transition(Action.RETRIEVE, EMPTY), OCCUPIED.interact(Input.SNEAK_EMPTY_HAND));
        assertEquals(new Transition(Action.PASS, OCCUPIED), OCCUPIED.interact(Input.OTHER));
    }
}
