package fr.philo.philosopher;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Partie 3.3 : ce qu'un philosophe reçoit des autres philosophes.
 *
 *   POST /tokens/request?from=2&ts=7   une demande horodatée
 *   POST /tokens/give?fork=3           on me donne le jeton de la fourchette 3
 *   POST /tokens/done?from=2&ts=7      la demande (2, 7) est terminée
 *   GET  /tokens                       mon état (pour observer)
 */
@RestController
@RequestMapping("/tokens")
public class TokenController {

    private final TokenProtocol protocol;

    public TokenController(TokenProtocol protocol) {
        this.protocol = protocol;
    }

    @PostMapping("/request")
    public void request(@RequestParam int from, @RequestParam long ts) {
        protocol.receiveRequest(from, ts);
    }

    @PostMapping("/give")
    public void give(@RequestParam int fork) {
        protocol.receiveToken(fork);
    }

    @PostMapping("/done")
    public void done(@RequestParam int from, @RequestParam long ts) {
        protocol.receiveDone(from, ts);
    }

    @GetMapping
    public Map<String, Object> state() {
        return protocol.snapshot();
    }
}
