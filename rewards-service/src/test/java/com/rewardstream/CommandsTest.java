package com.rewardstream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;

class CommandsTest {
    @Test
    void invalidReplayKeyNeverTouchesDatabase() {
        var stores = mock(Stores.class);
        var commands = new Commands(stores);
        assertThrows(Problem.class, () -> commands.purchase(" ",null));
        verifyNoInteractions(stores);
    }

    @Test
    void sortOnlyAcceptsSupportedDirections() {
        assertThrows(Problem.class, () -> History.order(0,1,"oldest"));
        assertThrows(Problem.class, () -> History.order(0,101,"asc"));
    }
}
