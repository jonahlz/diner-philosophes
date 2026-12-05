package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Partie 3.3 / partie 4 : test d'INTÉGRATION du protocole à jetons, par HTTP.
 *
 * On démarre 3 vrais microservices philosophes (3 applications Spring Boot dans la même JVM),
 * sur les ports 18081, 18082 et 18083, en mode « tokens », sans superviseur.
 * Ils s'échangent de vraies requêtes HTTP (demandes, jetons, DONE).
 * On vérifie que chacun finit par manger plusieurs fois : la diffusion et le transfert des jetons
 * fonctionnent, sans interblocage ni famine.
 * (Le moniteur n'est pas démarré : les philosophes affichent « moniteur injoignable » et continuent.)
 */
class TokenHttpIntegrationTest {

    private static final int N = 3;
    private static final int BASE_PORT = 18080;

    @Test
    void troisPhilosophesMangentChacunPlusieursFoisEnSEchangeantLesJetonsParHttp() throws InterruptedException {
        List<ConfigurableApplicationContext> philosophers = new ArrayList<>();
        try {
            for (int i = 1; i <= N; i++) {
                philosophers.add(new SpringApplicationBuilder(PhilosopherApplication.class).run(
                        "--server.port=" + (BASE_PORT + i),
                        "--philosopher.id=" + i,
                        "--philosophers.count=" + N,
                        "--philosopher.mode=tokens",
                        "--peers.base-port=" + BASE_PORT,
                        "--monitor.url=http://localhost:1"));
            }

            // On attend (au plus 60 s) que chaque philosophe ait mangé 2 fois.
            long deadline = System.currentTimeMillis() + 60_000;
            while (!everyoneAteAtLeast(philosophers, 2) && System.currentTimeMillis() < deadline) {
                Thread.sleep(500);
            }

            for (ConfigurableApplicationContext p : philosophers) {
                Map<String, Object> state = p.getBean(TokenProtocol.class).snapshot();
                System.out.println("État final : " + state);
            }
            assertTrue(everyoneAteAtLeast(philosophers, 2), "un philosophe n'a pas pu manger");
        } finally {
            for (ConfigurableApplicationContext p : philosophers) {
                p.close();
            }
        }
    }

    private boolean everyoneAteAtLeast(List<ConfigurableApplicationContext> philosophers, int meals) {
        for (ConfigurableApplicationContext p : philosophers) {
            int eaten = (int) p.getBean(TokenProtocol.class).snapshot().get("meals");
            if (eaten < meals) {
                return false;
            }
        }
        return true;
    }
}
