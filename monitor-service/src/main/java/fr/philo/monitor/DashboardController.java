package fr.philo.monitor;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    @Autowired
    private EventStore eventStore;

    public record PhilosopherView(
            int id,
            String state,
            long clock,
            int mealCount,
            boolean missingEvents,
            List<Event> history) {
    }

    @GetMapping("/")
    public String dashboard(Model model) {

        List<PhilosopherView> philosophers = new ArrayList<>();

        synchronized (eventStore) {
            for (int id = 1; id <= 5; id++) {

                philosophers.add(new PhilosopherView(
                        id,
                        eventStore.getCurrentState(id),
                        eventStore.getLastClock(id),
                        eventStore.getMealCount(id),
                        eventStore.hasMissingEvents(id),
                        eventStore.getEventsByPhilosopher(id)
                ));
            }
        }

        model.addAttribute("philosophers", philosophers);

        return "index";
    }
}