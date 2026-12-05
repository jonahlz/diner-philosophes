package fr.philo.monitor;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EventController {

    @Autowired
    private EventStore eventStore;

    @PostMapping("/events")
    public void receiveEvent(@RequestBody Event event) {
        eventStore.addEvent(event);
    }

    @GetMapping("/events")
    public List<Event> getEvents() {
        return eventStore.getEvents();
    }
}