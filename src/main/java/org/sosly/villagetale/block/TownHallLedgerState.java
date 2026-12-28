package org.sosly.villagetale.block;

enum TownHallLedgerState {
    EMPTY, OCCUPIED;

    enum Input { LEDGER, EMPTY_HAND, SNEAK_EMPTY_HAND, OTHER }

    enum Action { PASS, PLACE, REJECT, OPEN, RETRIEVE }

    record Transition(Action action, TownHallLedgerState next) {}

    Transition interact(Input input) {
        return switch (this) {
            case EMPTY -> switch (input) {
                case LEDGER -> new Transition(Action.PLACE, OCCUPIED);
                case EMPTY_HAND, SNEAK_EMPTY_HAND, OTHER -> new Transition(Action.PASS, EMPTY);
            };
            case OCCUPIED -> switch (input) {
                case LEDGER -> new Transition(Action.REJECT, OCCUPIED);
                case EMPTY_HAND -> new Transition(Action.OPEN, OCCUPIED);
                case SNEAK_EMPTY_HAND -> new Transition(Action.RETRIEVE, EMPTY);
                case OTHER -> new Transition(Action.PASS, OCCUPIED);
            };
        };
    }
}
