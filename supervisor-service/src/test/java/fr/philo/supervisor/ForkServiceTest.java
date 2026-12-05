package fr.philo.supervisor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * Partie 2 : jeu de tests de la version naïve.
 *
 * - Les tests « fonctionnement_* » vérifient ce qui marche.
 * - Les tests « faille_* » PASSENT quand la faille existe : ils prouvent le problème.
 *   Quand on corrigera le superviseur (partie 3), ces tests devront échouer, puis être inversés.
 */
class ForkServiceTest {

    // ---------- Ce qui fonctionne ----------

    @Test
    void fonctionnement_prendreUneFourchetteLibre() {
        ForkService forks = new ForkService(5, 0, false);

        assertTrue(forks.take(2, 1));
        assertFalse(forks.isFree(2));
        assertEquals(List.of(0, 1, 0, 0, 0), forks.owners());
    }

    @Test
    void fonctionnement_refuserUneFourchetteDejaPrise() {
        ForkService forks = new ForkService(5, 0, false);
        forks.take(2, 1);

        assertFalse(forks.take(2, 3));
    }

    @Test
    void fonctionnement_rendreUneFourchette() {
        ForkService forks = new ForkService(5, 0, false);
        forks.take(2, 1);
        forks.release(2, 1);

        assertTrue(forks.isFree(2));
    }

    @Test
    void fonctionnement_numeroDeFourchetteInvalide() {
        ForkService forks = new ForkService(5, 0, false);

        assertThrows(IllegalArgumentException.class, () -> forks.take(6, 1));
    }

    // ---------- Les failles ----------

    /**
     * Faille 1 — interblocage.
     * Chaque philosophe i prend sa fourchette de gauche (i). Ensuite, chacun demande
     * celle de droite (i+1) : elle est tenue par son voisin. Personne ne peut manger,
     * personne ne rend rien : le système est bloqué pour toujours.
     */
    @Test
    void faille_interblocageQuandChacunTientSaFourchetteGauche() {
        ForkService forks = new ForkService(5, 0, false);
        for (int p = 1; p <= 5; p++) {
            assertTrue(forks.take(p, p)); // fourchette gauche
        }

        for (int p = 1; p <= 5; p++) {
            int droite = p % 5 + 1;
            assertFalse(forks.take(droite, p), "le philosophe " + p + " n'obtient pas sa fourchette droite");
        }
    }

    /**
     * Faille 2 — n'importe qui peut rendre une fourchette.
     * Le philosophe 3 « rend » la fourchette tenue par le philosophe 1 : le superviseur accepte.
     */
    @Test
    void faille_unPhilosophePeutRendreLaFourchetteDunAutre() {
        ForkService forks = new ForkService(5, 0, false);
        forks.take(1, 1);

        forks.release(1, 3);

        assertTrue(forks.isFree(1)); // le philosophe 1 croit toujours la tenir !
    }

    /**
     * Faille 3 — aucun contrôle de cohérence.
     * Le philosophe 1 n'utilise que les fourchettes 1 et 2, mais il peut prendre la 4.
     */
    @Test
    void faille_unPhilosophePeutPrendreUneFourchetteQuiNestPasLaSienne() {
        ForkService forks = new ForkService(5, 0, false);

        assertTrue(forks.take(4, 1));
    }

    /**
     * Faille 4 — accès concurrents (section critique non protégée).
     * 10 threads, comme 10 requêtes HTTP simultanées, demandent la MÊME fourchette.
     * Le délai de 50 ms élargit la fenêtre entre « lire » et « écrire ».
     * Résultat : plusieurs threads reçoivent « true » -> une fourchette donnée à plusieurs.
     */
    @Test
    void faille_uneFourchetteDonneeAPlusieursPhilosophesEnMemeTemps() throws InterruptedException {
        ForkService forks = new ForkService(5, 50, false);
        int nbThreads = 10;
        CountDownLatch depart = new CountDownLatch(1);
        CountDownLatch fin = new CountDownLatch(nbThreads);
        AtomicInteger nbSucces = new AtomicInteger();

        for (int t = 1; t <= nbThreads; t++) {
            int philosophe = t;
            new Thread(() -> {
                try {
                    depart.await(); // tous les threads partent au même moment
                    if (forks.take(1, philosophe)) {
                        nbSucces.incrementAndGet();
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

        System.out.println("Nombre de philosophes qui croient tenir la fourchette 1 : " + nbSucces.get());
        assertTrue(nbSucces.get() > 1, "la fourchette 1 a été donnée à plusieurs philosophes");
    }
}
