package fr.philo.philosopher.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.philo.philosopher.graph.GraphModel.DegreeTask;
import fr.philo.philosopher.graph.GraphModel.Edge;
import fr.philo.philosopher.graph.GraphModel.Graph;
import fr.philo.philosopher.graph.GraphModel.ReachTask;

/** Partie 5 : tests unitaires des calculs (sans réseau). */
class GraphAlgorithmsTest {

    /**
     * Graphe :  0 — 1 — 2 — 3, avec 2 partitions : {0, 2} et {1, 3}.
     * Les 3 arêtes sont « à cheval » sur les deux partitions.
     * Chaque Worker ne compte que ses propres nœuds : aucun degré n'est compté deux fois.
     */
    @Test
    void uneAreteAChevalNEstPasCompteeDeuxFois() {
        Graph graph = new Graph(4, List.of(new Edge(0, 1), new Edge(1, 2), new Edge(2, 3)));

        List<DegreeTask> tasks = GraphAlgorithms.splitForDegrees(graph, 2);

        assertEquals(List.of(0, 2), tasks.get(0).nodes());
        assertEquals(Map.of(0, 1, 2, 2), GraphAlgorithms.degrees(tasks.get(0)));
        assertEquals(Map.of(1, 2, 3, 1), GraphAlgorithms.degrees(tasks.get(1)));
    }

    /** Sur un graphe aléatoire, la fusion des résultats partiels = le calcul séquentiel. */
    @Test
    void laFusionDesResultatsPartielsEgaleLeCalculSequentiel() {
        Graph graph = GraphAlgorithms.randomGraph(1000, 5000, 42);

        for (int parts = 1; parts <= 4; parts++) {
            Map<Integer, Integer> merged = new HashMap<>();
            for (DegreeTask task : GraphAlgorithms.splitForDegrees(graph, parts)) {
                merged.putAll(GraphAlgorithms.degrees(task));
            }
            assertEquals(GraphAlgorithms.degreesSequential(graph), merged, parts + " partitions");
        }
    }

    @Test
    void laSommeDesDegresVautDeuxFoisLeNombreDAretes() {
        Graph graph = GraphAlgorithms.randomGraph(500, 2000, 7);

        int sum = GraphAlgorithms.degreesSequential(graph).values().stream().mapToInt(Integer::intValue).sum();

        assertEquals(2 * 2000, sum);
    }

    /**
     * Partition {0, 2, 4} avec les arcs 0→2, 2→4, 4→1.
     * Depuis 0, le Worker avance chez lui (0, 2, 4), puis note 1 (chez un autre Worker) sans l'explorer.
     */
    @Test
    void leParcoursLocalAvanceDansSaPartitionEtSArreteALaFrontiere() {
        ReachTask task = new ReachTask(List.of(0, 2, 4),
                List.of(new Edge(0, 2), new Edge(2, 4), new Edge(4, 1)),
                List.of(0));

        Set<Integer> reached = new HashSet<>(GraphAlgorithms.localReach(task));

        assertEquals(Set.of(0, 2, 4, 1), reached);
    }

    @Test
    void accessibiliteSequentielleDansUnGrapheOriente() {
        Graph graph = new Graph(4, List.of(new Edge(0, 1), new Edge(1, 2)));

        assertTrue(GraphAlgorithms.reachableSequential(graph, 0, 2));
        assertFalse(GraphAlgorithms.reachableSequential(graph, 2, 0)); // les arcs ont un sens
        assertFalse(GraphAlgorithms.reachableSequential(graph, 0, 3)); // 3 est isolé
    }
}
