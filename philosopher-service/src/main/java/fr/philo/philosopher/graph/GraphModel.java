package fr.philo.philosopher.graph;

import java.util.List;
import java.util.Map;

/**
 * Partie 5 : les données échangées entre le Master et les Workers (converties en JSON).
 * Les nœuds sont numérotés de 0 à nodeCount - 1.
 */
public final class GraphModel {

    private GraphModel() {
    }

    /** Une arête (ou un arc, pour l'accessibilité qui utilise un graphe orienté) de from vers to. */
    public record Edge(int from, int to) {
    }

    public record Graph(int nodeCount, List<Edge> edges) {
    }

    /** Tâche « degrés » : les nœuds dont le Worker est propriétaire et les arêtes qui les touchent. */
    public record DegreeTask(List<Integer> nodes, List<Edge> edges) {
    }

    /** Réponse : le degré de chacun des nœuds de la tâche. */
    public record DegreeResult(Map<Integer, Integer> degrees) {
    }

    /**
     * Tâche « accessibilité » (un tour du parcours) : la partition du Worker
     * (ses nœuds et les arcs qui en partent) et les nœuds de la frontière qui lui appartiennent.
     */
    public record ReachTask(List<Integer> nodes, List<Edge> edges, List<Integer> frontier) {
    }

    /** Réponse : tous les nœuds atteints depuis la frontière. */
    public record ReachResult(List<Integer> reached) {
    }
}
