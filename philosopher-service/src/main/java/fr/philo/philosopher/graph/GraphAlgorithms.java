package fr.philo.philosopher.graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import fr.philo.philosopher.graph.GraphModel.DegreeTask;
import fr.philo.philosopher.graph.GraphModel.Edge;
import fr.philo.philosopher.graph.GraphModel.Graph;
import fr.philo.philosopher.graph.GraphModel.ReachTask;

/**
 * Partie 5 : les calculs, sans réseau (faciles à tester).
 *
 * Partitionnement : le nœud v appartient à la partition « v modulo nombre de parts ».
 * Simple, et chaque partition reçoit à peu près le même nombre de nœuds.
 */
public final class GraphAlgorithms {

    private GraphAlgorithms() {
    }

    public static int owner(int node, int parts) {
        return node % parts;
    }

    // ---------- Degrés (graphe non orienté) ----------

    /**
     * Découpe le travail en « parts » tâches.
     * Une arête entre deux partitions différentes est envoyée aux DEUX partitions concernées,
     * mais chaque Worker ne compte que l'extrémité dont il est propriétaire : pas de double comptage.
     */
    public static List<DegreeTask> splitForDegrees(Graph graph, int parts) {
        List<List<Integer>> nodes = new ArrayList<>();
        List<List<Edge>> edges = new ArrayList<>();
        for (int p = 0; p < parts; p++) {
            nodes.add(new ArrayList<>());
            edges.add(new ArrayList<>());
        }
        for (int v = 0; v < graph.nodeCount(); v++) {
            nodes.get(owner(v, parts)).add(v);
        }
        for (Edge e : graph.edges()) {
            int a = owner(e.from(), parts);
            int b = owner(e.to(), parts);
            edges.get(a).add(e);
            if (b != a) {
                edges.get(b).add(e); // arête « à cheval » : envoyée aux deux propriétaires
            }
        }
        List<DegreeTask> tasks = new ArrayList<>();
        for (int p = 0; p < parts; p++) {
            tasks.add(new DegreeTask(nodes.get(p), edges.get(p)));
        }
        return tasks;
    }

    /** Travail d'un Worker : le degré de SES nœuds uniquement. */
    public static Map<Integer, Integer> degrees(DegreeTask task) {
        Set<Integer> mine = new HashSet<>(task.nodes());
        Map<Integer, Integer> degrees = new HashMap<>();
        for (int v : task.nodes()) {
            degrees.put(v, 0);
        }
        for (Edge e : task.edges()) {
            if (mine.contains(e.from())) {
                degrees.merge(e.from(), 1, Integer::sum);
            }
            if (mine.contains(e.to())) {
                degrees.merge(e.to(), 1, Integer::sum);
            }
        }
        return degrees;
    }

    /** Version séquentielle (un seul processus) : sert de référence dans les tests et les mesures. */
    public static Map<Integer, Integer> degreesSequential(Graph graph) {
        return degrees(splitForDegrees(graph, 1).get(0));
    }

    // ---------- Accessibilité (graphe orienté) ----------

    /** Une partition par Worker : ses nœuds et les arcs qui en PARTENT. Calculée une seule fois. */
    public static List<ReachTask> splitForReach(Graph graph, int parts) {
        List<List<Integer>> nodes = new ArrayList<>();
        List<List<Edge>> edges = new ArrayList<>();
        for (int p = 0; p < parts; p++) {
            nodes.add(new ArrayList<>());
            edges.add(new ArrayList<>());
        }
        for (int v = 0; v < graph.nodeCount(); v++) {
            nodes.get(owner(v, parts)).add(v);
        }
        for (Edge e : graph.edges()) {
            edges.get(owner(e.from(), parts)).add(e);
        }
        List<ReachTask> partitions = new ArrayList<>();
        for (int p = 0; p < parts; p++) {
            partitions.add(new ReachTask(nodes.get(p), edges.get(p), List.of()));
        }
        return partitions;
    }

    /**
     * Travail d'un Worker pour un tour : parcours en largeur À L'INTÉRIEUR de sa partition,
     * en partant de la frontière. Il avance tant qu'il reste chez lui ; un nœud d'une autre
     * partition est noté comme atteint, mais c'est son propriétaire qui l'explorera au tour suivant.
     */
    public static List<Integer> localReach(ReachTask task) {
        Set<Integer> mine = new HashSet<>(task.nodes());
        Map<Integer, List<Integer>> successors = new HashMap<>();
        for (Edge e : task.edges()) {
            successors.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e.to());
        }
        Set<Integer> reached = new HashSet<>(task.frontier());
        Deque<Integer> queue = new ArrayDeque<>(task.frontier());
        while (!queue.isEmpty()) {
            int u = queue.poll();
            for (int v : successors.getOrDefault(u, List.of())) {
                if (reached.add(v) && mine.contains(v)) {
                    queue.add(v); // v est chez moi : je continue le parcours
                }
            }
        }
        return new ArrayList<>(reached);
    }

    /** Version séquentielle : parcours en largeur classique de s vers t. */
    public static boolean reachableSequential(Graph graph, int s, int t) {
        Map<Integer, List<Integer>> successors = new HashMap<>();
        for (Edge e : graph.edges()) {
            successors.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e.to());
        }
        Set<Integer> visited = new HashSet<>(List.of(s));
        Deque<Integer> queue = new ArrayDeque<>(List.of(s));
        while (!queue.isEmpty()) {
            int u = queue.poll();
            if (u == t) {
                return true;
            }
            for (int v : successors.getOrDefault(u, List.of())) {
                if (visited.add(v)) {
                    queue.add(v);
                }
            }
        }
        return false;
    }

    // ---------- Génération d'un graphe aléatoire (pour les démos et les mesures) ----------

    /** Même graine = même graphe : les résultats sont reproductibles. */
    public static Graph randomGraph(int nodeCount, int edgeCount, long seed) {
        Random random = new Random(seed);
        List<Edge> edges = new ArrayList<>(edgeCount);
        while (edges.size() < edgeCount) {
            int a = random.nextInt(nodeCount);
            int b = random.nextInt(nodeCount);
            if (a != b) {
                edges.add(new Edge(a, b));
            }
        }
        return new Graph(nodeCount, edges);
    }
}
