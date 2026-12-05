package fr.philo.philosopher;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Comme dans le TP Resilience4j : on déclare UN RestTemplate partagé par toute l'application.
 *
 * On lui donne des délais maximum. Sans eux, si le moniteur ne répond plus,
 * le philosophe resterait bloqué indéfiniment sur son appel HTTP.
 */
@Configuration
public class RestConfig {

    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000); // 1 s pour établir la connexion
        factory.setReadTimeout(2000);    // 2 s pour recevoir la réponse
        return new RestTemplate(factory);
    }
}
