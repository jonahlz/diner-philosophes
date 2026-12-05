package fr.philo.supervisor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Partie 4 : test d'INTÉGRATION.
 *
 * Contrairement à ForkServiceTest (on appelle directement les méthodes Java),
 * ici Spring démarre le vrai superviseur, avec son serveur Tomcat, sur un port libre au hasard.
 * On lui envoie de vraies requêtes HTTP, comme le ferait un philosophe.
 * Chaque requête est donc traitée par un thread de Tomcat : c'est la situation réelle de la partie 3.
 *
 * - processing-delay-ms=20 : élargit la fenêtre « vérifier / réserver » pour que le test soit parlant.
 * - @DirtiesContext : on redémarre un superviseur neuf (fourchettes libres) avant chaque test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "supervisor.processing-delay-ms=20")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SupervisorHttpIntegrationTest {

    /** Client HTTP fourni par Spring pour les tests ; il connaît déjà le port choisi. */
    @Autowired
    private TestRestTemplate http;

    @Test
    void unPhilosophePrendPuisRendSesFourchettesParHttp() {
        Boolean pris = http.postForObject("/forks/take-both?philosopherId=1", null, Boolean.class);
        assertTrue(pris);
        assertEquals(List.of(1, 1, 0, 0, 0), etatDesFourchettes());

        http.postForObject("/forks/release-both?philosopherId=1", null, Void.class);
        assertEquals(List.of(0, 0, 0, 0, 0), etatDesFourchettes());
    }

    @Test
    void uneFourchetteInconnueDonneUneErreur400() {
        ResponseEntity<String> reponse = http.getForEntity("/forks/9", String.class);

        assertEquals(HttpStatus.BAD_REQUEST, reponse.getStatusCode());
    }

    /**
     * Test de concurrence : les 5 philosophes envoient leur requête HTTP au même moment.
     * Avec le verrou (activé par défaut), deux voisins ne doivent jamais manger ensemble,
     * et au moins un philosophe doit manger (pas d'interblocage).
     */
    @Test
    void cinqRequetesSimultaneesNeDonnentJamaisUneFourchetteADeuxVoisins() throws InterruptedException {
        List<Integer> mangent = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch depart = new CountDownLatch(1);
        CountDownLatch fin = new CountDownLatch(5);

        for (int p = 1; p <= 5; p++) {
            int philosophe = p;
            new Thread(() -> {
                try {
                    depart.await();
                    Boolean pris = http.postForObject(
                            "/forks/take-both?philosopherId=" + philosophe, null, Boolean.class);
                    if (Boolean.TRUE.equals(pris)) {
                        mangent.add(philosophe);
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

        System.out.println("Par HTTP, philosophes qui mangent : " + mangent + " ; fourchettes : " + etatDesFourchettes());
        assertTrue(mangent.size() >= 1 && mangent.size() <= 2);
        for (int p : mangent) {
            assertFalse(mangent.contains(p % 5 + 1), "deux voisins mangent avec la même fourchette");
        }
    }

    @SuppressWarnings("unchecked")
    private List<Integer> etatDesFourchettes() {
        return http.getForObject("/forks", List.class);
    }
}
