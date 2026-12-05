package fr.philo.philosopher.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.sun.net.httpserver.HttpServer;

import fr.philo.philosopher.PhilosopherApplication;
import fr.philo.philosopher.graph.GraphModel.Graph;
import fr.philo.philosopher.graph.MasterService.ReachAnswer;

/**
 * Partie 5 : test d'INTÉGRATION Master–Worker par HTTP.
 *
 * On démarre 3 vrais philosophes en mode « graph » (ports 19081 à 19083) qui jouent les Workers.
 * Le Master est créé directement dans le test, avec la liste de Workers choisie par chaque test :
 * - 3 Workers qui marchent ;
 * - un Worker éteint (personne n'écoute sur le port 19089) ;
 * - un Worker trop lent (petit serveur qui met 3 s à répondre, alors que le Master n'attend que 1 s).
 * Dans tous les cas, le résultat doit être identique au calcul séquentiel.
 */
class MasterWorkerIntegrationTest {

    private static final String W1 = "http://localhost:19081";
    private static final String W2 = "http://localhost:19082";
    private static final String W3 = "http://localhost:19083";
    private static final String DEAD = "http://localhost:19089";
    private static String slow;

    private static final List<ConfigurableApplicationContext> workers = new ArrayList<>();
    private static HttpServer slowServer;

    @BeforeAll
    static void startWorkers() throws IOException {
        for (int i = 1; i <= 3; i++) {
            workers.add(new SpringApplicationBuilder(PhilosopherApplication.class).run(
                    "--server.port=" + (19080 + i),
                    "--philosopher.id=" + (i + 1),
                    "--philosopher.mode=graph"));
        }
        slowServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        slowServer.createContext("/", exchange -> {
            // Il lit d'abord la tâche (comme un vrai Worker), PUIS il « calcule » très lentement.
            exchange.getRequestBody().readAllBytes();
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        slowServer.start();
        slow = "http://localhost:" + slowServer.getAddress().getPort();
    }

    @AfterAll
    static void stopWorkers() {
        workers.forEach(ConfigurableApplicationContext::close);
        slowServer.stop(0);
    }

    private static MasterService master(String... urls) {
        return new MasterService(String.join(",", urls), 1000);
    }

    @Test
    void troisWorkersCalculentLesDegres() {
        Graph graph = GraphAlgorithms.randomGraph(5000, 20000, 1);

        Map<Integer, Integer> degrees = master(W1, W2, W3).degrees(graph, 3);

        assertEquals(GraphAlgorithms.degreesSequential(graph), degrees);
    }

    @Test
    void unWorkerEteintSaTacheEstRelancee() {
        Graph graph = GraphAlgorithms.randomGraph(5000, 20000, 2);

        Map<Integer, Integer> degrees = master(W1, DEAD, W2).degrees(graph, 3);

        assertEquals(GraphAlgorithms.degreesSequential(graph), degrees);
    }

    @Test
    void unWorkerTropLentSaTacheEstRelancee() {
        Graph graph = GraphAlgorithms.randomGraph(5000, 20000, 3);

        long start = System.currentTimeMillis();
        Map<Integer, Integer> degrees = master(W1, slow, W2).degrees(graph, 3);
        long elapsed = System.currentTimeMillis() - start;

        assertEquals(GraphAlgorithms.degreesSequential(graph), degrees);
        assertTrue(elapsed < 3000, "le Master aurait dû abandonner le Worker lent au bout de 1 s");
    }

    @Test
    void aucunWorkerDisponibleLeMasterCalculeSeul() {
        Graph graph = GraphAlgorithms.randomGraph(1000, 3000, 4);

        Map<Integer, Integer> degrees = master(DEAD).degrees(graph, 1);

        assertEquals(GraphAlgorithms.degreesSequential(graph), degrees);
    }

    /** Graphe orienté peu dense : certains nœuds sont accessibles depuis 0, d'autres non. */
    @Test
    void accessibiliteIdentiqueAuCalculSequentiel() {
        Graph graph = GraphAlgorithms.randomGraph(2000, 2600, 5);
        MasterService master = master(W1, W2, W3);

        int reachableCount = 0;
        for (int t = 1; t <= 40; t++) {
            ReachAnswer answer = master.reachable(graph, 0, t, 3);
            assertEquals(GraphAlgorithms.reachableSequential(graph, 0, t), answer.reachable(), "0 -> " + t);
            if (answer.reachable()) {
                reachableCount++;
            }
        }
        System.out.println("Accessibles depuis 0 parmi 1..40 : " + reachableCount);
        assertTrue(reachableCount > 0 && reachableCount < 40, "le graphe de test doit avoir les deux cas");
    }

    /** Mesures de performance (affichées, pas vérifiées) : temps des degrés selon le nombre de Workers. */
    @Test
    void mesuresDePerformance() {
        MasterService master = master(W1, W2, W3);
        int[][] sizes = { { 10_000, 50_000 }, { 100_000, 500_000 } };

        System.out.println("MESURE nœuds | arêtes | Workers | temps (ms)");
        for (int[] size : sizes) {
            Graph graph = GraphAlgorithms.randomGraph(size[0], size[1], 1);
            master.degrees(graph, 3); // échauffement (la 1re requête est toujours plus lente)
            for (int w = 0; w <= 3; w++) {
                long start = System.currentTimeMillis();
                Map<Integer, Integer> degrees = master.degrees(graph, w);
                long millis = System.currentTimeMillis() - start;
                System.out.println("MESURE " + size[0] + " | " + size[1] + " | " + w + " | " + millis);
                assertEquals(size[0], degrees.size());
            }
        }
    }
}
