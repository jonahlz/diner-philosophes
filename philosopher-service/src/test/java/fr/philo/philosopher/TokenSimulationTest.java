package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;

import org.junit.jupiter.api.Test;

/**
 * Partie 3.3 : test de CONCURRENCE du protocole à jetons, avec 5 philosophes.
 *
 * Chaque philosophe tourne dans son propre thread et mange 20 fois.
 * Les messages ne passent pas par HTTP : un faux réseau appelle directement les autres philosophes
 * (ce qui est plus rapide et reproductible, mais aussi concurrent : plusieurs threads s'appellent en même temps).
 *
 * On vérifie les 3 propriétés demandées par le sujet :
 *  - exclusion mutuelle : une fourchette n'est jamais utilisée par deux philosophes en même temps ;
 *  - pas d'interblocage : tous les threads finissent ;
 *  - pas de famine : chacun a mangé ses 20 repas.
 */
class TokenSimulationTest {

    private static final int N = 5;
    private static final int MEALS = 20;

    /** Faux réseau en mémoire : un message = un appel direct de méthode sur le destinataire. */
    static class InMemoryPeers implements Peers {
        final List<TokenProtocol> table = new ArrayList<>(); // index 0 = philosophe 1

        @Override
        public void broadcastRequest(int from, long ts) {
            for (int j = 1; j <= N; j++) {
                if (j != from) {
                    table.get(j - 1).receiveRequest(from, ts);
                }
            }
        }

        @Override
        public void broadcastDone(int from, long ts) {
            for (int j = 1; j <= N; j++) {
                if (j != from) {
                    table.get(j - 1).receiveDone(from, ts);
                }
            }
        }

        @Override
        public boolean sendToken(int to, int fork) {
            table.get(to - 1).receiveToken(fork);
            return true;
        }
    }

    @Test
    void cinqPhilosophesMangentSansConflitNiInterblocageNiFamine() throws InterruptedException {
        InMemoryPeers network = new InMemoryPeers();
        for (int i = 1; i <= N; i++) {
            network.table.add(new TokenProtocol(i, N, network));
        }

        // forkUsers[f] = nombre de philosophes qui mangent en ce moment avec la fourchette f
        AtomicIntegerArray forkUsers = new AtomicIntegerArray(N + 1);
        AtomicBoolean conflict = new AtomicBoolean(false);
        AtomicIntegerArray meals = new AtomicIntegerArray(N + 1);

        List<Thread> threads = new ArrayList<>();
        for (int i = 1; i <= N; i++) {
            int id = i;
            TokenProtocol me = network.table.get(i - 1);
            Thread t = new Thread(() -> {
                Random random = new Random();
                for (int m = 0; m < MEALS; m++) {
                    me.askForks();
                    while (!me.tryStartEating()) {
                        sleep(1);
                    }
                    // --- en train de manger ---
                    int left = id;
                    int right = id % N + 1;
                    // « | » et non « || » : on veut incrémenter les DEUX compteurs dans tous les cas
                    if (forkUsers.incrementAndGet(left) > 1 | forkUsers.incrementAndGet(right) > 1) {
                        conflict.set(true);
                    }
                    sleep(random.nextInt(3));
                    forkUsers.decrementAndGet(left);
                    forkUsers.decrementAndGet(right);
                    meals.incrementAndGet(id);
                    // --- fin du repas ---
                    me.finishEating();
                    sleep(random.nextInt(3)); // penser
                }
            });
            threads.add(t);
            t.start();
        }

        for (Thread t : threads) {
            t.join(20_000); // si un thread n'a pas fini en 20 s, on considère qu'il est bloqué
        }

        for (Thread t : threads) {
            assertFalse(t.isAlive(), "un philosophe est bloqué : interblocage ou famine");
        }
        assertFalse(conflict.get(), "une fourchette a été utilisée par deux philosophes en même temps");
        for (int i = 1; i <= N; i++) {
            assertEquals(MEALS, meals.get(i), "le philosophe " + i + " n'a pas mangé tous ses repas");
        }
        for (int f = 1; f <= N; f++) {
            int holders = 0;
            for (TokenProtocol p : network.table) {
                if (p.hasToken(f)) {
                    holders++;
                }
            }
            assertTrue(holders == 1, "le jeton de la fourchette " + f + " existe en " + holders + " exemplaires");
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
