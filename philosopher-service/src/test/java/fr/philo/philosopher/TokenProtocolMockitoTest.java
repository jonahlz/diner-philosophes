package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/**
 * Partie 4 : tests unitaires avec MOCKITO.
 *
 * Mockito fabrique automatiquement un faux objet (un « mock ») à partir d'une interface :
 *  - when(...).thenReturn(...) : on choisit ce que le faux renvoie ;
 *  - verify(...)               : on vérifie quelles méthodes ont été appelées, avec quels arguments.
 * Ici, le mock remplace les autres philosophes (l'interface Peers) : pas de réseau, pas de Spring.
 * (TokenProtocolTest fait la même chose « à la main » avec RecordingPeers.)
 */
class TokenProtocolMockitoTest {

    @Test
    void diffuseSaDemandeAvecLHorodatageDeLamport() {
        Peers peers = mock(Peers.class);
        TokenProtocol p1 = new TokenProtocol(1, 5, peers);

        p1.askForks();

        verify(peers).broadcastRequest(1, 1); // id 1, horloge 1
    }

    @Test
    void donneLeJetonAUneDemandePlusAncienne() {
        Peers peers = mock(Peers.class);
        when(peers.sendToken(anyInt(), anyInt())).thenReturn(true); // l'envoi réussit
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);
        p2.askForks();                       // (1, 2)

        p2.receiveRequest(1, 1);             // (1, 1) : plus ancienne

        verify(peers).sendToken(1, 2);       // jeton de F2 envoyé au philosophe 1
    }

    @Test
    void neDonneRienSiSaDemandeEstPlusAncienne() {
        Peers peers = mock(Peers.class);
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);
        p2.askForks();                       // ts = 1

        p2.receiveRequest(1, 5);             // ts = 5 : plus récente

        verify(peers, never()).sendToken(anyInt(), anyInt());
    }

    /** InOrder vérifie l'ORDRE des appels : DONE doit partir avant le jeton. */
    @Test
    void aLaFinDuRepasEnvoieDoneAvantLeJeton() {
        Peers peers = mock(Peers.class);
        when(peers.sendToken(anyInt(), anyInt())).thenReturn(true);
        TokenProtocol p1 = new TokenProtocol(1, 5, peers);
        p1.askForks();
        p1.receiveToken(2);
        assertTrue(p1.tryStartEating());
        p1.receiveRequest(5, 1);             // P5 attend F1 pendant le repas

        p1.finishEating();

        InOrder ordre = inOrder(peers);
        ordre.verify(peers).broadcastDone(1, 1);
        ordre.verify(peers).sendToken(5, 1);
    }

    /** Si l'envoi échoue, le jeton est gardé puis renvoyé à la retransmission suivante. */
    @Test
    void reessaieDEnvoyerLeJetonApresUnEchec() {
        Peers peers = mock(Peers.class);
        when(peers.sendToken(1, 2)).thenReturn(false, true); // 1er essai : échec ; 2e : succès
        TokenProtocol p2 = new TokenProtocol(2, 5, peers);

        p2.receiveRequest(1, 1);             // 1er essai, échoue : P2 garde le jeton
        assertTrue(p2.hasToken(2));

        p2.retransmit();                     // 2e essai, réussit

        verify(peers, times(2)).sendToken(1, 2);
    }
}
