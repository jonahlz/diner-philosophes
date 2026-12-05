package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import com.sun.net.httpserver.HttpServer;

/**
 * Partie 4 : test de RÉSILIENCE — un service qui répond trop lentement.
 *
 * On démarre un petit serveur HTTP (fourni par le JDK) qui met 5 secondes à répondre.
 * On utilise le VRAI RestTemplate de l'application (RestConfig : délai de lecture de 2 s).
 * On vérifie que le philosophe abandonne au bout d'environ 2 s, sans planter,
 * au lieu de rester bloqué aussi longtemps que le service lent.
 */
class SlowServiceResilienceTest {

    private HttpServer slowServer;
    private String slowUrl;
    private final RestTemplate restTemplate = new RestConfig().restTemplate();

    @BeforeEach
    void startSlowServer() throws IOException {
        slowServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0); // port 0 = port libre au hasard
        slowServer.createContext("/", exchange -> {
            try {
                Thread.sleep(5000); // le service « rame »
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        slowServer.start();
        slowUrl = "http://localhost:" + slowServer.getAddress().getPort();
    }

    @AfterEach
    void stopSlowServer() {
        slowServer.stop(0);
    }

    @Test
    void unSuperviseurTropLentEstConsidereCommeUnRefus() {
        SupervisorClient client = new SupervisorClient(restTemplate, slowUrl);

        long start = System.currentTimeMillis();
        boolean taken = client.takeBoth(1);
        long elapsed = System.currentTimeMillis() - start;

        assertFalse(taken);
        System.out.println("Abandon au bout de " + elapsed + " ms");
        assertTrue(elapsed < 4000, "le philosophe aurait dû abandonner après 2 s, pas attendre 5 s");
    }

    @Test
    void unMoniteurTropLentNeBloquePasLePhilosophe() {
        MonitorClient client = new MonitorClient(restTemplate, slowUrl);

        long start = System.currentTimeMillis();
        assertDoesNotThrow(() -> client.send(new Event(1, "HUNGRY", 1)));
        long elapsed = System.currentTimeMillis() - start;

        assertTrue(elapsed < 4000, "le philosophe aurait dû abandonner après 2 s, pas attendre 5 s");
    }
}
