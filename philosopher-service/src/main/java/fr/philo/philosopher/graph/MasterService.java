package fr.philo.philosopher.graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import fr.philo.philosopher.graph.GraphModel.DegreeResult;
import fr.philo.philosopher.graph.GraphModel.DegreeTask;
import fr.philo.philosopher.graph.GraphModel.Graph;
import fr.philo.philosopher.graph.GraphModel.ReachResult;
import fr.philo.philosopher.graph.GraphModel.ReachTask;

/**
 * Partie 5 : côté MASTER. Découpe le graphe, envoie les tâches aux Workers EN PARALLÈLE,
 * puis rassemble les résultats.
 *
 * Tolérance aux pannes : si un Worker ne répond pas (éteint, ou trop lent : délai dépassé),
 * la tâche est RELANCÉE sur le Worker suivant. Si plus aucun ne répond, le Master la calcule lui-même.
 * C'est sans danger car une tâche est une fonction pure : la refaire donne exactement le même résultat,
 * et le Master ne garde qu'UN résultat par tâche (une réponse tardive est simplement abandonnée).
 */
@Service
public class MasterService {

    private final List<String> workers;
    private final RestTemplate restTemplate;

    public MasterService(@Value("${graph.workers}") String workerUrls,
                         @Value("${graph.worker-timeout-ms}") int timeoutMs) {
        this.workers = new ArrayList<>();
        for (String url : workerUrls.split(",")) {
            if (!url.isBlank()) {
                workers.add(url.trim());
            }
        }
        // RestTemplate à part : les calculs peuvent être plus longs que les 2 s du RestTemplate des philosophes.
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(timeoutMs);
        this.restTemplate = new RestTemplate(factory);
    }

    public List<String> workers() {
        return workers;
    }

    // ---------- Degrés ----------

    /** Calcule le degré de chaque nœud avec les « workerCount » premiers Workers (0 = tout en local). */
    public Map<Integer, Integer> degrees(Graph graph, int workerCount) {
        checkWorkerCount(workerCount);
        if (workerCount == 0) {
            return GraphAlgorithms.degreesSequential(graph);
        }
        List<DegreeTask> tasks = GraphAlgorithms.splitForDegrees(graph, workerCount);
        List<DegreeResult> results = dispatch(tasks, workerCount, "/worker/degrees", DegreeResult.class,
                task -> new DegreeResult(GraphAlgorithms.degrees(task)));

        // Les partitions sont disjointes : chaque nœud apparaît dans UN seul résultat, on fusionne.
        Map<Integer, Integer> degrees = new HashMap<>();
        for (DegreeResult r : results) {
            degrees.putAll(r.degrees());
        }
        return degrees;
    }

    // ---------- Accessibilité ----------

    /** Résultat d'un calcul d'accessibilité : la réponse et le nombre de tours (allers-retours Master/Workers). */
    public record ReachAnswer(boolean reachable, int rounds) {
    }

    /**
     * Parcours en largeur « par tours » :
     * à chaque tour, chaque Worker explore sa partition depuis les nœuds de la frontière qui lui appartiennent ;
     * le Master rassemble les nœuds atteints ; les nouveaux forment la frontière du tour suivant.
     * On s'arrête dès que t est atteint, ou quand plus aucun nouveau nœud n'apparaît.
     */
    public ReachAnswer reachable(Graph graph, int s, int t, int workerCount) {
        checkWorkerCount(workerCount);
        if (workerCount == 0) {
            return new ReachAnswer(GraphAlgorithms.reachableSequential(graph, s, t), 1);
        }
        List<ReachTask> partitions = GraphAlgorithms.splitForReach(graph, workerCount);
        Set<Integer> visited = new HashSet<>(List.of(s));
        List<Integer> frontier = List.of(s);
        int rounds = 0;

        while (!frontier.isEmpty() && !visited.contains(t)) {
            rounds++;
            // On répartit la frontière selon le propriétaire de chaque nœud.
            List<List<Integer>> frontierByWorker = new ArrayList<>();
            for (int p = 0; p < workerCount; p++) {
                frontierByWorker.add(new ArrayList<>());
            }
            for (int v : frontier) {
                frontierByWorker.get(GraphAlgorithms.owner(v, workerCount)).add(v);
            }
            List<ReachTask> tasks = new ArrayList<>();
            for (int p = 0; p < workerCount; p++) {
                tasks.add(new ReachTask(partitions.get(p).nodes(), partitions.get(p).edges(), frontierByWorker.get(p)));
            }

            List<ReachResult> results = dispatch(tasks, workerCount, "/worker/reach", ReachResult.class,
                    task -> new ReachResult(GraphAlgorithms.localReach(task)));

            List<Integer> next = new ArrayList<>();
            for (ReachResult r : results) {
                for (int v : r.reached()) {
                    if (visited.add(v)) {
                        next.add(v);
                    }
                }
            }
            frontier = next;
        }
        return new ReachAnswer(visited.contains(t), rounds);
    }

    private void checkWorkerCount(int workerCount) {
        if (workerCount < 0 || workerCount > workers.size()) {
            throw new IllegalArgumentException("nombre de Workers entre 0 et " + workers.size() + " : " + workerCount);
        }
    }

    // ---------- Distribution des tâches ----------

    /**
     * Envoie la tâche i au Worker i, toutes en même temps (un thread par tâche),
     * et attend toutes les réponses. Renvoie les résultats dans l'ordre des tâches.
     */
    private <T, R> List<R> dispatch(List<T> tasks, int workerCount, String path, Class<R> resultType,
                                    Function<T, R> computeLocally) {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            List<Future<R>> futures = new ArrayList<>();
            for (int i = 0; i < tasks.size(); i++) {
                int taskNumber = i;
                futures.add(pool.submit(() -> runTask(taskNumber, tasks.get(taskNumber), workerCount, path,
                        resultType, computeLocally)));
            }
            List<R> results = new ArrayList<>();
            for (Future<R> f : futures) {
                results.add(f.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("calcul interrompu", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("erreur pendant le calcul", e.getCause());
        } finally {
            pool.shutdown();
        }
    }

    /** Essaie le Worker prévu, puis les suivants ; en dernier recours, le Master calcule lui-même. */
    private <T, R> R runTask(int taskNumber, T task, int workerCount, String path, Class<R> resultType,
                             Function<T, R> computeLocally) {
        for (int attempt = 0; attempt < workerCount; attempt++) {
            String worker = workers.get((taskNumber + attempt) % workerCount);
            try {
                R result = restTemplate.postForObject(worker + path, task, resultType);
                if (attempt > 0) {
                    System.out.println("Master : tâche " + taskNumber + " relancée et réussie sur " + worker);
                }
                return result;
            } catch (RestClientException e) {
                System.out.println("Master : " + worker + " indisponible ou trop lent pour la tâche " + taskNumber
                        + " (" + e.getClass().getSimpleName() + "), on la relance ailleurs");
            }
        }
        System.out.println("Master : aucun Worker disponible, je calcule la tâche " + taskNumber + " moi-même");
        return computeLocally.apply(task);
    }
}
