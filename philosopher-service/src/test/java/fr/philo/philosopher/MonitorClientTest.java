package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

/**
 * Test unitaire de MonitorClient, sans démarrer le vrai moniteur.
 * MockRestServiceServer intercepte les appels du RestTemplate et joue le rôle du moniteur.
 */
class MonitorClientTest {

    private MockRestServiceServer fakeMonitor;
    private MonitorClient client;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        fakeMonitor = MockRestServiceServer.bindTo(restTemplate).build();
        client = new MonitorClient(restTemplate, "http://localhost:8090");
    }

    @Test
    void envoieLeJsonDuContrat() {
        // On vérifie l'URL, la méthode et le JSON exact prévu dans CONTRAT_API.md
        fakeMonitor.expect(requestTo("http://localhost:8090/events"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"philosopherId\":1,\"type\":\"HUNGRY\",\"clock\":3}", true))
                .andRespond(withSuccess());

        client.send(new Event(1, "HUNGRY", 3));

        fakeMonitor.verify(); // échoue si la requête attendue n'a pas été faite
    }

    @Test
    void neLancePasDExceptionSiLeMoniteurEstEnErreur() {
        fakeMonitor.expect(requestTo("http://localhost:8090/events"))
                .andRespond(withServerError());

        assertDoesNotThrow(() -> client.send(new Event(1, "EATING", 4)));
    }
}
