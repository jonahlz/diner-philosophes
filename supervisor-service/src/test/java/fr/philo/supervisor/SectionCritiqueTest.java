package fr.philo.supervisor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

/**
 * Partie 3 : le philosophe demande ses deux fourchettes en une seule requête (takeBoth).
 *
 * - 3.1 sans verrou : le test montre qu'une fourchette peut être donnée à deux voisins.
 * - 3.2 avec verrou : les mêmes situations ne posent plus de problème.
 */
class SectionCritiqueTest {

    // ---------- Ce que fait takeBoth (un seul thread) ----------

    @Test
    void donneLesDeuxFourchettesSiEllesSontLibres() {
        ForkService forks = new ForkService(5, 0, true);

        assertTrue(forks.takeBoth(5));
        assertEquals(List.of(5, 0, 0, 0, 5), forks.owners()); // le 5 a les fourchettes 5 et 1
    }

    /** Pas de « détention et attente » : si une seule est libre, on ne réserve RIEN. */
    @Test
    void refuseSansRienReserverSiUneSeuleFourchetteEstLibre() {
        ForkService forks = new ForkService(5, 0, true);
        forks.takeBoth(2); // le 2 tient les fourchettes 2 et 3

        assertFalse(forks.takeBoth(1)); // le 1 veut 1 et 2 : la 2 est prise
        assertEquals(List.of(0, 2, 2, 0, 0), forks.owners()); // la fourchette 1 est restée libre
    }

    @Test
    void seulLeDetenteurPeutRendreSesFourchettes() {
        ForkService forks = new ForkService(5, 0, true);
        forks.takeBoth(1);

        forks.releaseBoth(2); // le 2 « rend » les fourchettes 2 et 3 : il n'en tient aucune
        assertEquals(List.of(1, 1, 0, 0, 0), forks.owners()); // la fourchette 2 reste au philosophe 1

        forks.releaseBoth(1);
        assertEquals(List.of(0, 0, 0, 0, 0), forks.owners());
    }

    // ---------- 3.1 Sans verrou ----------

    /**
     * Les philosophes 1 et 2 partagent la fourchette 2.
     * Ils demandent en même temps. Sans verrou, les deux threads lisent « libre »
     * avant que l'un des deux n'écrive : ils mangent tous les deux avec la fourchette 2.
     */
    @Test
    void sansVerrou_deuxVoisinsObtiennentLaMemeFourchette() throws InterruptedException {
        ForkService forks = new ForkService(5, 50, false);

        List<Integer> mangent = demandentEnMemeTemps(forks, 1, 2);

        System.out.println("Sans verrou, philosophes qui mangent : " + mangent);
        assertEquals(2, mangent.size(), "la fourchette 2 a été donnée aux deux voisins");
    }

    // ---------- 3.2 Avec verrou ----------

    @Test
    void avecVerrou_unSeulDesDeuxVoisinsMange() throws InterruptedException {
        ForkService forks = new ForkService(5, 50, true);

        List<Integer> mangent = demandentEnMemeTemps(forks, 1, 2);

        System.out.println("Avec verrou, philosophes qui mangent : " + mangent);
        assertEquals(1, mangent.size());
    }

    /**
     * Les 5 philosophes demandent en même temps.
     * - Pas de fourchette partagée : deux voisins ne mangent jamais ensemble.
     * - Pas d'interblocage : au moins un philosophe mange.
     * (Avec 5 fourchettes, au plus 2 philosophes peuvent manger en même temps.)
     */
    @Test
    void avecVerrou_cinqPhilosophesEnMemeTemps() throws InterruptedException {
        ForkService forks = new ForkService(5, 10, true);

        List<Integer> mangent = demandentEnMemeTemps(forks, 1, 2, 3, 4, 5);

        System.out.println("Avec verrou, philosophes qui mangent : " + mangent);
        assertTrue(mangent.size() >= 1 && mangent.size() <= 2);
        for (int p : mangent) {
            int voisinDeDroite = p % 5 + 1;
            assertFalse(mangent.contains(voisinDeDroite),
                    "les voisins " + p + " et " + voisinDeDroite + " mangent avec la même fourchette");
        }
    }

    /**
     * Lance un thread par philosophe (comme des requêtes HTTP simultanées) ;
     * ils appellent takeBoth au même moment. Renvoie ceux qui ont obtenu leurs fourchettes.
     */
    private List<Integer> demandentEnMemeTemps(ForkService forks, int... philosophes) throws InterruptedException {
        List<Integer> mangent = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch depart = new CountDownLatch(1);
        CountDownLatch fin = new CountDownLatch(philosophes.length);

        for (int p : philosophes) {
            new Thread(() -> {
                try {
                    depart.await(); // tous les threads partent au même moment
                    if (forks.takeBoth(p)) {
                        mangent.add(p);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    fin.countDown();
                }
            }).start();
        }
        depart.countDown();
        fin.await();
        return mangent;
    }
}
