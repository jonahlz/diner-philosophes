package fr.philo.philosopher;

/**
 * Partie 3.3 : comment un philosophe parle aux autres philosophes.
 *
 * C'est une interface pour pouvoir tester le protocole SANS HTTP :
 *  - en vrai, PeerClient envoie des requêtes HTTP ;
 *  - dans les tests, une fausse implémentation appelle directement les autres philosophes.
 */
public interface Peers {

    /** Envoie la demande (horodatée) du philosophe « from » à tous les autres. */
    void broadcastRequest(int from, long ts);

    /** Prévient tous les autres que la demande « ts » du philosophe « from » est terminée. */
    void broadcastDone(int from, long ts);

    /** Donne le jeton de la fourchette « fork » au philosophe « to ». false si l'envoi a échoué. */
    boolean sendToken(int to, int fork);
}
