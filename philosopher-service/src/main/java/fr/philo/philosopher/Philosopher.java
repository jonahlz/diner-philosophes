package fr.philo.philosopher;

import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Un philosophe. Cycle infini : penser -> HUNGRY -> EATING -> DONE -> penser ...
 *
 * Deux modes (propriété philosopher.mode) :
 *  - "spoiled"    : partie 1, philosophe gâté, aucune fourchette à demander ;
 *  - "supervisor" : partie 2, il demande ses deux fourchettes au superviseur, une par une ;
 *  - "both"       : partie 3, il demande ses deux fourchettes en UNE seule requête.
 *
 * Fourchettes : le philosophe i utilise la fourchette i (gauche) et la fourchette i+1 (droite),
 * avec un retour à 1 après N (le philosophe 5 utilise les fourchettes 5 et 1).
 */
@Component
public class Philosopher {

    private final int id;
    private final String mode;
    private final int count;
    private final long delayBetweenForksMs;
    private final MonitorClient monitor;
    private final SupervisorClient supervisor;
    private final Random random = new Random();

    /**
     * Horloge logique locale : +1 juste avant chaque événement envoyé.
     * Pas besoin de la protéger (synchronized) : un seul thread la modifie, celui de live().
     */
    private long clock = 0;

    public Philosopher(@Value("${philosopher.id}") int id,
                       @Value("${philosopher.mode}") String mode,
                       @Value("${philosophers.count}") int count,
                       @Value("${philosopher.delay-between-forks-ms}") long delayBetweenForksMs,
                       MonitorClient monitor,
                       SupervisorClient supervisor) {
        this.id = id;
        this.mode = mode;
        this.count = count;
        this.delayBetweenForksMs = delayBetweenForksMs;
        this.monitor = monitor;
        this.supervisor = supervisor;
    }

    /**
     * Appelée par Spring quand l'application a fini de démarrer.
     * On lance la boucle dans un thread à part : si on bouclait ici,
     * on bloquerait le démarrage de Spring.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        System.out.println("Philosophe " + id + " démarre en mode " + mode
                + " (fourchettes " + leftFork(id) + " et " + rightFork(id, count) + ")");
        new Thread(this::live, "philosophe-" + id).start();
    }

    private void live() {
        while (true) {
            System.out.println("Philosophe " + id + " pense");
            pause(1000, 3000);

            sendEvent("HUNGRY");
            if (mode.equals("supervisor")) {
                takeForks();
            } else if (mode.equals("both")) {
                takeBothForks();
            }

            sendEvent("EATING");
            pause(1000, 2000);

            if (mode.equals("supervisor")) {
                supervisor.release(leftFork(id), id);
                supervisor.release(rightFork(id, count), id);
            } else if (mode.equals("both")) {
                supervisor.releaseBoth(id);
            }
            sendEvent("DONE");
        }
    }

    /** Partie 2 : prend la fourchette de gauche, PUIS celle de droite (une par une). */
    private void takeForks() {
        takeFork(leftFork(id));
        // Temps mis pour attraper la 2e fourchette. En l'augmentant, on rend l'interblocage
        // plus probable : tout le monde a le temps de prendre sa fourchette de gauche.
        pause(delayBetweenForksMs, delayBetweenForksMs);
        takeFork(rightFork(id, count));
    }

    /** Demande la fourchette jusqu'à l'obtenir (attente active, sans limite de temps). */
    private void takeFork(int fork) {
        System.out.println("Philosophe " + id + " veut la fourchette " + fork);
        while (true) {
            // Comme dans le sujet : on demande d'abord si elle est libre, puis on la demande.
            if (supervisor.isFree(fork) && supervisor.take(fork, id)) {
                System.out.println("Philosophe " + id + " a obtenu la fourchette " + fork);
                return;
            }
            pause(200, 500);
        }
    }

    /**
     * Partie 3 : demande les deux fourchettes en une seule requête, jusqu'à les obtenir.
     * Si c'est refusé, il ne garde rien : ses voisins peuvent manger pendant qu'il attend.
     */
    private void takeBothForks() {
        System.out.println("Philosophe " + id + " veut les fourchettes "
                + leftFork(id) + " et " + rightFork(id, count));
        while (!supervisor.takeBoth(id)) {
            pause(200, 500);
        }
        System.out.println("Philosophe " + id + " a obtenu ses deux fourchettes");
    }

    static int leftFork(int id) {
        return id;
    }

    static int rightFork(int id, int count) {
        return id % count + 1; // 1->2, 2->3, ..., 5->1
    }

    private void sendEvent(String type) {
        clock++;
        Event event = new Event(id, type, clock);
        System.out.println("Philosophe " + id + " -> " + type + " (horloge " + clock + ")");
        monitor.send(event);
    }

    /** Attend une durée aléatoire entre min et max millisecondes. */
    private void pause(long minMs, long maxMs) {
        try {
            Thread.sleep(minMs + (long) random.nextInt((int) (maxMs - minMs) + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
