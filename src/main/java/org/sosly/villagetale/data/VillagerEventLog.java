package org.sosly.villagetale.data;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class VillagerEventLog {
    private final Deque<VillagerActivity> events = new ArrayDeque<>();

    public void record(VillagerActivity activity, int capacity) {
        while (events.size() >= capacity) {
            events.removeLast();
        }
        events.addFirst(activity);
    }

    public List<VillagerActivity> newestFirst(int capacity) {
        while (events.size() > capacity) {
            events.removeLast();
        }
        return new ArrayList<>(events);
    }
}
