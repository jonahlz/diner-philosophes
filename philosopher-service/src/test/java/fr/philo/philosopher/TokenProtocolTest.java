package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Partie 3.3 : tests unitaires d'UN philosophe du protocole à jetons.
 * Les autres philosophes sont remplacés par un faux « Peers » qui note les messages envoyés.
 */
class TokenProtocolTest {

    /** Faux réseau : enregistre ce qui est envoyé au lieu de faire du HTTP. */
    static class RecordingPeers implements Peers {
        final List<String> sent = new ArrayList<>();
        boolean tokenDeliveryWorks = true;

        @Override
        public void broadcastRequest(int from, long ts) {
            sent.add("REQUEST " + from + " ts=" + ts);
        }

        @Override
        public void broadcastDone(int from, long ts) {
            sent.add("DONE " + from + " ts=" + ts);
        }

        @Override
        public boolean sendToken(int to, int fork) {
            sent.add("TOKEN F" + fork + " -> P" + to);
            return tokenDeliveryWorks;
        }
    }

    @Test
    void auDepartLePhilosopheNAQueSonPropreJeton() {
        TokenProtocol p1 = new TokenProtocol(1, 5, new RecordingPeers());

        assertTrue(p1.hasToken(1));
        assertFalse(p1.hasToken(2));
        p1.askForks();
        assertFalse(p1.tryStartEating()); // il lui manque le jeton de F2
    }

    @Test
    void lHorlogeDeLamportPrendLeMaxPlusUn() {
        RecordingPeers peers = new RecordingPeers();
        TokenProtocol p1 = new TokenProtocol(1, 5, peers);

        p1.receiveRequest(3, 10);      // max(0, 10) + 1
        assertEquals(11, p1.lamport());

        p1.askForks();                 // +1 avant d'envoyer
        assertEquals(List.of("REQUEST 1 ts=12"), peers.sent);
    }

    @Test
    void lOrdreEstTotalLIdDepartageLesEgalites() {
        assertTrue(TokenProtocol.isBefore(1, 5, 2, 1));  // horodatage plus petit
        assertTrue(TokenProtocol.isBefore(3, 1, 3, 2));  // égalité : le plus petit id passe
        assertFalse(TokenProtocol.isBefore(3, 2, 3, 1));
    }

    /** Trace de CONCEPTION_3.3.md : P2 rend F2 à P1, dont la demande est plus ancienne que la sienne. */
    @Test
    void donneSonJetonAUneDemandePlusAncienneMemeSIlAFaim() {
        RecordingPeers peers = new RecordingPeers();
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);
        p2.askForks();              // demande de P2 : (1, 2)

        p2.receiveRequest(1, 1);    // demande de P1 : (1, 1), plus ancienne

        assertTrue(peers.sent.contains("TOKEN F2 -> P1"));
        assertFalse(p2.hasToken(2));
    }

    @Test
    void gardeSonJetonSiSaDemandeEstLaPlusAncienne() {
        RecordingPeers peers = new RecordingPeers();
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);
        p2.askForks();              // demande de P2 : ts=1

        p2.receiveRequest(1, 5);    // demande de P1 : ts=5, plus récente

        assertTrue(p2.hasToken(2));
        assertFalse(peers.sent.stream().anyMatch(m -> m.startsWith("TOKEN")));
    }

    @Test
    void pendantLeRepasIlGardeToutPuisEnvoieDoneAvantLesJetons() {
        RecordingPeers peers = new RecordingPeers();
        TokenProtocol p1 = new TokenProtocol(1, 5, peers);
        p1.askForks();
        p1.receiveToken(2);
        assertTrue(p1.tryStartEating());

        p1.receiveRequest(5, 1);    // P5 veut F5 et F1 pendant que P1 mange
        assertTrue(p1.hasToken(1)); // il ne la donne pas en plein repas

        peers.sent.clear();
        p1.finishEating();
        assertEquals(List.of("DONE 1 ts=1", "TOKEN F1 -> P5"), peers.sent);
    }

    @Test
    void unDoneObsoleteNeSupprimePasUneNouvelleDemande() {
        TokenProtocol p1 = new TokenProtocol(1, 5, new RecordingPeers());
        p1.receiveRequest(3, 7);

        p1.receiveDone(3, 4);       // concerne une ancienne demande de P3
        assertTrue(p1.knowsRequestOf(3));

        p1.receiveDone(3, 7);
        assertFalse(p1.knowsRequestOf(3));
    }

    /** Résilience : si le destinataire ne répond pas, le jeton n'est pas perdu. */
    @Test
    void unJetonQuiNaPasPuEtreEnvoyeEstGarde() {
        RecordingPeers peers = new RecordingPeers();
        peers.tokenDeliveryWorks = false;
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);

        p2.receiveRequest(1, 1);

        assertTrue(peers.sent.contains("TOKEN F2 -> P1")); // il a essayé
        assertTrue(p2.hasToken(2));                        // mais il l'a toujours
    }
}
