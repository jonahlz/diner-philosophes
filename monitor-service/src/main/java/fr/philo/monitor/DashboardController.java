package fr.philo.monitor;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    @Autowired
    private EventStore eventStore;

    @Value("${philosophers.count:5}")
    private int philosopherCount;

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
            for (int id = 1; id <= philosopherCount; id++) {

                philosophers.add(new PhilosopherView(
                        id,
                        eventStore.getCurrentState(id),
                        eventStore.getLastClock(id),
                        eventStore.getMealCount(id),
                        eventStore.hasMissingEvents(id),
                        getRecentHistory(id)
                ));
            }
        }

        model.addAttribute("philosophers", philosophers);

        return "index";
    }

    private List<Event> getRecentHistory(int philosopherId) {

        List<Event> history =
                eventStore.getEventsByPhilosopher(philosopherId);

        int start = Math.max(0, history.size() - 15);

        return history.subList(start, history.size());
    }
}