package fr.philo.supervisor;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST du superviseur. Le contrôleur ne fait que traduire HTTP <-> appels au ForkService.
 *
 *   GET  /forks                                   -> [0, 3, 0, 0, 1]  (détenteur de chaque fourchette, 0 = libre)
 *   GET  /forks/{fork}                            -> true si libre
 *   POST /forks/{fork}/take?philosopherId=3       -> true si obtenue, false sinon
 *   POST /forks/{fork}/release?philosopherId=3    -> 200
 *   POST /forks/take-both?philosopherId=3         -> true si les deux fourchettes sont obtenues (partie 3)
 *   POST /forks/release-both?philosopherId=3      -> 200 (partie 3)
 */
@RestController
@RequestMapping("/forks")
public class ForkController {

    private final ForkService forkService;

    public ForkController(ForkService forkService) {
        this.forkService = forkService;
    }

    @GetMapping
    public List<Integer> all() {
        return forkService.owners();
    }

    @GetMapping("/{fork}")
    public boolean isFree(@PathVariable int fork) {
        return forkService.isFree(fork);
    }

    @PostMapping("/{fork}/take")
    public boolean take(@PathVariable int fork, @RequestParam int philosopherId) {
        return forkService.take(fork, philosopherId);
    }

    @PostMapping("/{fork}/release")
    public void release(@PathVariable int fork, @RequestParam int philosopherId) {
        forkService.release(fork, philosopherId);
    }

    /** Partie 3 : demande les deux fourchettes d'un coup. true si obtenues toutes les deux. */
    @PostMapping("/take-both")
    public boolean takeBoth(@RequestParam int philosopherId) {
        return forkService.takeBoth(philosopherId);
    }

    /** Partie 3 : rend les deux fourchettes. */
    @PostMapping("/release-both")
    public void releaseBoth(@RequestParam int philosopherId) {
        forkService.releaseBoth(philosopherId);
    }

    /** Numéro de fourchette invalide -> 400 Bad Request au lieu d'une erreur 500. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badFork(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }
}
