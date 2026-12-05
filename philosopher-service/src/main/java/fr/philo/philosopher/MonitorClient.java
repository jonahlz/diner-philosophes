package fr.philo.philosopher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Envoie les événements du philosophe au monitor-service (POST /events).
 *
 * Règle du contrat : si le moniteur est éteint ou en erreur, le philosophe
 * ne s'arrête pas. On attrape l'erreur, on l'affiche, et on continue.
 */
@Service
public class MonitorClient {

    private final RestTemplate restTemplate;
    private final String monitorUrl;

    public MonitorClient(RestTemplate restTemplate, @Value("${monitor.url}") String monitorUrl) {
        this.restTemplate = restTemplate;
        this.monitorUrl = monitorUrl;
    }

    public void send(Event event) {
        try {
            restTemplate.postForObject(monitorUrl + "/events", event, Void.class);
        } catch (RestClientException e) {
            System.out.println("   (moniteur injoignable : " + e.getClass().getSimpleName() + ")");
        }
    }
}
