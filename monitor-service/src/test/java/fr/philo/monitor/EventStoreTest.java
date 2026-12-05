package fr.philo.monitor;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EventStoreTest {

    private EventStore eventStore;

    @BeforeEach
    void setUp() {
        eventStore = new EventStore();
    }

    @Test
    void testAddEvent() {

        Event event = new Event(1, "HUNGRY", 1);

        eventStore.addEvent(event);

        assertEquals(1, eventStore.getEvents().size());
        assertEquals(event, eventStore.getEvents().get(0));
    }

    @Test
    void testEventOrder() {

        eventStore.addEvent(new Event(1, "HUNGRY", 1));
        eventStore.addEvent(new Event(1, "DONE", 3));
        eventStore.addEvent(new Event(1, "EATING", 2));

        List<Event> history = eventStore.getEventsByPhilosopher(1);

        assertEquals(1, history.get(0).clock());
        assertEquals(2, history.get(1).clock());
        assertEquals(3, history.get(2).clock());
    }

    @Test
    void testCurrentState() {

        assertEquals("THINKING", eventStore.getCurrentState(1));

        eventStore.addEvent(new Event(1, "HUNGRY", 1));

        assertEquals("HUNGRY", eventStore.getCurrentState(1));

        eventStore.addEvent(new Event(1, "DONE", 3));
        eventStore.addEvent(new Event(1, "EATING", 2));

        assertEquals("THINKING", eventStore.getCurrentState(1));
        assertEquals(3, eventStore.getLastClock(1));
    }

    @Test
    void testMealCount() {

        eventStore.addEvent(new Event(1, "HUNGRY", 1));
        eventStore.addEvent(new Event(1, "EATING", 2));
        eventStore.addEvent(new Event(1, "DONE", 3));
        eventStore.addEvent(new Event(1, "HUNGRY", 4));
        eventStore.addEvent(new Event(1, "EATING", 5));

        assertEquals(2, eventStore.getMealCount(1));
        assertEquals(0, eventStore.getMealCount(2));
    }

    @Test
    void testMissingEvents() {

        eventStore.addEvent(new Event(1, "HUNGRY", 1));
        eventStore.addEvent(new Event(1, "DONE", 3));

        assertTrue(eventStore.hasMissingEvents(1));

        eventStore.addEvent(new Event(1, "EATING", 2));

        assertFalse(eventStore.hasMissingEvents(1));
    }
    
    @Test
    void testConcurrentEvents() throws InterruptedException {

        Thread[] threads = new Thread[5];

        for (int i = 0; i < threads.length; i++) {

            int philosopherId = i + 1;

            threads[i] = new Thread(() -> {

                for (int clock = 1; clock <= 100; clock++) {
                    eventStore.addEvent(
                        new Event(philosopherId, "HUNGRY", clock)
                    );
                }
            });

            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertEquals(500, eventStore.getEvents().size());

        for (int id = 1; id <= 5; id++) {
            assertEquals(100,
                    eventStore.getEventsByPhilosopher(id).size());

            assertFalse(eventStore.hasMissingEvents(id));
        }
    }
}