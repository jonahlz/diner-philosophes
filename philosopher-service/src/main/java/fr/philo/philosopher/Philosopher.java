package fr.philo.philosopher;

import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Partie 1 : un philosophe « gâté ».
 * Il ne partage aucune ressource : il peut manger quand il veut.
 *
 * Cycle infini : penser -> avoir faim (HUNGRY) -> manger (EATING) -> fini (DONE) -> penser ...
 */
@Component
public class Philosopher {

    private final int id;
    private final MonitorClient monitor;
    private final Random random = new Random();

    /**
     * Horloge logique locale : +1 juste avant chaque événement envoyé.
     * Pas besoin de la protéger (synchronized) : un seul thread la modifie, celui de live().
     */
    private long clock = 0;

    public Philosopher(@Value("${philosopher.id}") int id, MonitorClient monitor) {
        this.id = id;
        this.monitor = monitor;
    }

    /**
     * Appelée par Spring quand l'application a fini de démarrer.
     * On lance la boucle dans un thread à part : si on bouclait ici,
     * on bloquerait le démarrage de Spring.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        new Thread(this::live, "philosophe-" + id).start();
    }

    private void live() {
        while (true) {
            System.out.println("Philosophe " + id + " pense");
            pause(1000, 3000);

            sendEvent("HUNGRY");

            sendEvent("EATING");
            pause(1000, 2000);

            sendEvent("DONE");
        }
    }

    private void sendEvent(String type) {
        clock++;
        Event event = new Event(id, type, clock);
        System.out.println("Philosophe " + id + " -> " + type + " (horloge " + clock + ")");
        monitor.send(event);
    }

    /** Attend une durée aléatoire entre min et max millisecondes. */
    private void pause(int minMs, int maxMs) {
        try {
            Thread.sleep(minMs + random.nextInt(maxMs - minMs + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
