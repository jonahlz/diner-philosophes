package fr.philo.philosopher.graph;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import fr.philo.philosopher.graph.GraphModel.Graph;
import fr.philo.philosopher.graph.MasterService.ReachAnswer;

/**
 * Partie 5 : on lance un calcul en ouvrant une URL du philosophe qui joue le Master.
 * Le graphe est généré aléatoirement (même graine = même graphe).
 *
 *   GET /master/degrees?nodes=10000&edges=50000            degrés, avec tous les Workers
 *   GET /master/reach?nodes=10000&edges=20000&from=0&to=42 accessibilité de from vers to
 *   GET /master/benchmark?nodes=100000&edges=500000        temps avec 0, 1, 2... Workers
 *
 * Chaque réponse indique aussi si le résultat est identique au calcul séquentiel (« correct »).
 */
@RestController
@RequestMapping("/master")
public class MasterController {

    private final MasterService master;

    public MasterController(MasterService master) {
        this.master = master;
    }

    @GetMapping("/degrees")
    public Map<String, Object> degrees(@RequestParam int nodes, @RequestParam int edges,
                                       @RequestParam(defaultValue = "1") long seed,
                                       @RequestParam(required = false) Integer workers) {
        int workerCount = workers != null ? workers : master.workers().size();
        Graph graph = GraphAlgorithms.randomGraph(nodes, edges, seed);

        long start = System.currentTimeMillis();
        Map<Integer, Integer> degrees = master.degrees(graph, workerCount);
        long millis = System.currentTimeMillis() - start;

        int sum = 0;
        int max = 0;
        for (int d : degrees.values()) {
            sum += d;
            max = Math.max(max, d);
        }
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("nodes", nodes);
        answer.put("edges", edges);
        answer.put("workers", workerCount);
        answer.put("millis", millis);
        answer.put("sumOfDegrees", sum); // doit valoir 2 x edges : chaque arête compte pour ses deux extrémités
        answer.put("maxDegree", max);
        answer.put("correct", degrees.equals(GraphAlgorithms.degreesSequential(graph)));
        return answer;
    }

    @GetMapping("/reach")
    public Map<String, Object> reach(@RequestParam int nodes, @RequestParam int edges,
                                     @RequestParam int from, @RequestParam int to,
                                     @RequestParam(defaultValue = "1") long seed,
                                     @RequestParam(required = false) Integer workers) {
        int workerCount = workers != null ? workers : master.workers().size();
        Graph graph = GraphAlgorithms.randomGraph(nodes, edges, seed);

        long start = System.currentTimeMillis();
        ReachAnswer result = master.reachable(graph, from, to, workerCount);
        long millis = System.currentTimeMillis() - start;

        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("from", from);
        answer.put("to", to);
        answer.put("reachable", result.reachable());
        answer.put("rounds", result.rounds());
        answer.put("workers", workerCount);
        answer.put("millis", millis);
        answer.put("correct", result.reachable() == GraphAlgorithms.reachableSequential(graph, from, to));
        return answer;
    }

    /** Même graphe, de 0 Worker (tout en local) à tous les Workers : temps de calcul des degrés. */
    @GetMapping("/benchmark")
    public List<Map<String, Object>> benchmark(@RequestParam int nodes, @RequestParam int edges) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int w = 0; w <= master.workers().size(); w++) {
            rows.add(degrees(nodes, edges, 1, w));
        }
        return rows;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }
}
