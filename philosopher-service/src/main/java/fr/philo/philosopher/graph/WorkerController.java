package fr.philo.philosopher.graph;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.philo.philosopher.graph.GraphModel.DegreeResult;
import fr.philo.philosopher.graph.GraphModel.DegreeTask;
import fr.philo.philosopher.graph.GraphModel.ReachResult;
import fr.philo.philosopher.graph.GraphModel.ReachTask;

/**
 * Partie 5 : côté WORKER. Chaque philosophe peut recevoir une tâche du Master.
 * Le Worker ne garde rien en mémoire entre deux tâches (« sans état ») :
 * une tâche peut donc être renvoyée à n'importe quel autre Worker sans problème.
 *
 *   POST /worker/degrees   reçoit une DegreeTask, renvoie le degré de ses nœuds
 *   POST /worker/reach     reçoit une ReachTask, renvoie les nœuds atteints
 */
@RestController
@RequestMapping("/worker")
public class WorkerController {

    @PostMapping("/degrees")
    public DegreeResult degrees(@RequestBody DegreeTask task) {
        System.out.println("Worker : calcul des degrés de " + task.nodes().size() + " nœuds");
        return new DegreeResult(GraphAlgorithms.degrees(task));
    }

    @PostMapping("/reach")
    public ReachResult reach(@RequestBody ReachTask task) {
        System.out.println("Worker : parcours depuis " + task.frontier().size() + " nœuds de la frontière");
        return new ReachResult(GraphAlgorithms.localReach(task));
    }
}
