package fr.philo.philosopher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Appels HTTP du philosophe vers le supervisor-service (partie 2).
 * Si le superviseur ne répond pas, on considère que la fourchette n'est pas disponible :
 * le philosophe réessaiera plus tard au lieu de planter.
 */
@Service
public class SupervisorClient {

    private final RestTemplate restTemplate;
    private final String supervisorUrl;

    public SupervisorClient(RestTemplate restTemplate, @Value("${supervisor.url}") String supervisorUrl) {
        this.restTemplate = restTemplate;
        this.supervisorUrl = supervisorUrl;
    }

    /** GET /forks/{fork} : la fourchette est-elle libre ? */
    public boolean isFree(int fork) {
        try {
            Boolean free = restTemplate.getForObject(supervisorUrl + "/forks/{fork}", Boolean.class, fork);
            return Boolean.TRUE.equals(free);
        } catch (RestClientException e) {
            System.out.println("   (superviseur injoignable : " + e.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** POST /forks/{fork}/take : demande la fourchette. */
    public boolean take(int fork, int philosopherId) {
        try {
            Boolean taken = restTemplate.postForObject(
                    supervisorUrl + "/forks/{fork}/take?philosopherId={id}", null, Boolean.class, fork, philosopherId);
            return Boolean.TRUE.equals(taken);
        } catch (RestClientException e) {
            System.out.println("   (superviseur injoignable : " + e.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** Partie 3 — POST /forks/take-both : demande les deux fourchettes d'un coup. */
    public boolean takeBoth(int philosopherId) {
        try {
            Boolean taken = restTemplate.postForObject(
                    supervisorUrl + "/forks/take-both?philosopherId={id}", null, Boolean.class, philosopherId);
            return Boolean.TRUE.equals(taken);
        } catch (RestClientException e) {
            System.out.println("   (superviseur injoignable : " + e.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** Partie 3 — POST /forks/release-both : rend les deux fourchettes. */
    public void releaseBoth(int philosopherId) {
        try {
            restTemplate.postForObject(
                    supervisorUrl + "/forks/release-both?philosopherId={id}", null, Void.class, philosopherId);
        } catch (RestClientException e) {
            System.out.println("   (superviseur injoignable : " + e.getClass().getSimpleName() + ")");
        }
    }

    /** POST /forks/{fork}/release : rend la fourchette. */
    public void release(int fork, int philosopherId) {
        try {
            restTemplate.postForObject(
                    supervisorUrl + "/forks/{fork}/release?philosopherId={id}", null, Void.class, fork, philosopherId);
        } catch (RestClientException e) {
            System.out.println("   (superviseur injoignable : " + e.getClass().getSimpleName() + ")");
        }
    }
}
