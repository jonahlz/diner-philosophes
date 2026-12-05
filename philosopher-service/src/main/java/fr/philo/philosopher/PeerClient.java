package fr.philo.philosopher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Partie 3.3 : messages HTTP entre philosophes (implémentation réelle de Peers).
 * Le philosophe j écoute sur le port base-port + j (8081 à 8085 par défaut).
 * Si un philosophe ne répond pas, on l'affiche et on continue : la retransmission rattrapera.
 */
@Service
public class PeerClient implements Peers {

    private final RestTemplate restTemplate;
    private final int count;
    private final String host;
    private final int basePort;

    public PeerClient(RestTemplate restTemplate,
                      @Value("${philosophers.count}") int count,
                      @Value("${peers.host}") String host,
                      @Value("${peers.base-port}") int basePort) {
        this.restTemplate = restTemplate;
        this.count = count;
        this.host = host;
        this.basePort = basePort;
    }

    @Override
    public void broadcastRequest(int from, long ts) {
        for (int j = 1; j <= count; j++) {
            if (j != from) {
                post(j, "/tokens/request?from={from}&ts={ts}", from, ts);
            }
        }
    }

    @Override
    public void broadcastDone(int from, long ts) {
        for (int j = 1; j <= count; j++) {
            if (j != from) {
                post(j, "/tokens/done?from={from}&ts={ts}", from, ts);
            }
        }
    }

    @Override
    public boolean sendToken(int to, int fork) {
        return post(to, "/tokens/give?fork={fork}", fork);
    }

    /** POST vers le philosophe j. true si la requête a réussi. */
    private boolean post(int j, String path, Object... params) {
        try {
            restTemplate.postForObject(urlOf(j) + path, null, Void.class, params);
            return true;
        } catch (RestClientException e) {
            System.out.println("   (philosophe " + j + " injoignable : " + e.getClass().getSimpleName() + ")");
            return false;
        }
    }

    private String urlOf(int j) {
        return "http://" + host + ":" + (basePort + j);
    }
}
