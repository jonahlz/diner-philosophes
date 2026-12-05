package fr.philo.monitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;

import org.springframework.stereotype.Service;

@Service
public class EventStore {

    private final List<Event> events = new ArrayList<>();

    public synchronized void addEvent(Event event) {
        events.add(event);
    }

    public synchronized List<Event> getEvents() {
        return new ArrayList<>(events);
    }

    public List<Event> getEventsByPhilosopher(int philosopherId) {

        List<Event> result = new ArrayList<>();

        for (Event event : getEvents()) {
            if (event.philosopherId() == philosopherId) {
                result.add(event);
            }
        }

        result.sort(Comparator.comparingLong(Event::clock));

        return result;
    }
    
    public String getCurrentState(int philosopherId) {

        List<Event> history = getEventsByPhilosopher(philosopherId);

        if (history.isEmpty()) {
            return "THINKING";
        }

        Event lastEvent = history.get(history.size() - 1);

        if ("DONE".equals(lastEvent.type())) {
            return "THINKING";
        }

        return lastEvent.type();
    }
    
    public long getLastClock(int philosopherId) {

        List<Event> history = getEventsByPhilosopher(philosopherId);

        if (history.isEmpty()) {
            return 0;
        }

        return history.get(history.size() - 1).clock();
    }
    
    public int getMealCount(int philosopherId) {

        int count = 0;

        for (Event event : getEventsByPhilosopher(philosopherId)) {
            if ("EATING".equals(event.type())) {
                count++;
            }
        }

        return count;
    }
    
    public boolean hasMissingEvents(int philosopherId) {

        List<Event> history = getEventsByPhilosopher(philosopherId);

        long expectedClock = 1;

        for (Event event : history) {

            if (event.clock() > expectedClock) {
                return true;
            }

            expectedClock = Math.max(expectedClock, event.clock() + 1);
        }

        return false;
    }
}