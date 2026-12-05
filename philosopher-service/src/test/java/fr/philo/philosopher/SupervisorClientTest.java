package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

/**
 * Test unitaire de SupervisorClient (partie 3), sans démarrer le vrai superviseur.
 * MockRestServiceServer joue le rôle du superviseur.
 */
class SupervisorClientTest {

    private MockRestServiceServer fakeSupervisor;
    private SupervisorClient client;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        fakeSupervisor = MockRestServiceServer.bindTo(restTemplate).build();
        client = new SupervisorClient(restTemplate, "http://localhost:8080");
    }

    @Test
    void takeBothAppelleLaBonneUrlEtLitLaReponse() {
        fakeSupervisor.expect(requestTo("http://localhost:8080/forks/take-both?philosopherId=3"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("true", MediaType.APPLICATION_JSON));

        assertTrue(client.takeBoth(3));
        fakeSupervisor.verify();
    }

    @Test
    void takeBothRenvoieFalseSiLeSuperviseurRefuse() {
        fakeSupervisor.expect(requestTo("http://localhost:8080/forks/take-both?philosopherId=3"))
                .andRespond(withSuccess("false", MediaType.APPLICATION_JSON));

        assertFalse(client.takeBoth(3));
    }

    /** Superviseur en panne : le philosophe ne plante pas, il considère simplement que c'est refusé. */
    @Test
    void takeBothRenvoieFalseSiLeSuperviseurEstEnErreur() {
        fakeSupervisor.expect(requestTo("http://localhost:8080/forks/take-both?philosopherId=3"))
                .andRespond(withServerError());

        assertFalse(client.takeBoth(3));
    }
}
