package dev.rafex.insightbloom.users.application.usecases;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TicketNaturalOrderTest {

    @Test
    void ordersNumbersInsideLabelsByValue() {
        final List<String> labels = new ArrayList<>(java.util.Arrays.asList("A10", "B1", "a2", "A1", "A02", null, "A"));
        labels.sort(TicketUseCase::naturalCompare);
        assertEquals(java.util.Arrays.asList(null, "A", "A1", "a2", "A02", "A10", "B1"), labels);
    }
}
