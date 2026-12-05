package fr.philo.monitor;

import java.util.ArrayList;
import java.util.List;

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
}