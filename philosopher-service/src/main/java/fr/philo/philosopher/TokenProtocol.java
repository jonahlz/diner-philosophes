package fr.philo.philosopher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Partie 3.3 : protocole distribué par jetons (voir le rapport, partie 3.3).
 *
 * - Chaque fourchette est un jeton unique. Au départ, le philosophe i a le jeton de la fourchette i.
 * - Pour manger, le philosophe i doit avoir les jetons de i et i+1.
 * - Une demande = (horloge de Lamport, id). Toutes les demandes sont classées dans le même ordre partout.
 * - Règle de transfert : si je ne mange pas, je donne chaque jeton à la demande la plus ancienne
 *   qui en a besoin, sauf si c'est la mienne.
 *
 * Concurrence : les messages arrivent sur plusieurs threads Tomcat en même temps.
 * L'état (horloge, jetons, demandes) est donc protégé par synchronized, comme le superviseur en 3.2.
 * RÈGLE IMPORTANTE : on n'envoie JAMAIS de message en tenant le verrou (voir transferTokens).
 */
@Service
public class TokenProtocol {

    /** Un jeton à envoyer : la fourchette et son destinataire. */
    record Transfer(int fork, int to) {
    }

    private final int id;
    private final int count;
    private final Peers peers;

    /** Horloge de Lamport. */
    private long lamport = 0;
    /** Fourchettes dont je détiens le jeton. */
    private final Set<Integer> tokens = new HashSet<>();
    /** Demandes en attente, y compris la mienne : philosophe -> horodatage de sa demande. */
    private final Map<Integer, Long> requests = new HashMap<>();
    private boolean eating = false;
    /** Nombre de repas terminés (pour observer et tester). */
    private int meals = 0;

    public TokenProtocol(@Value("${philosopher.id}") int id,
                         @Value("${philosophers.count}") int count,
                         Peers peers) {
        this.id = id;
        this.count = count;
        this.peers = peers;
        tokens.add(id); // au départ, Pi détient le jeton de Fi
    }

    // ---------- Appelé par la boucle du philosophe ----------

    /** J'ai faim : j'horodate ma demande et je la diffuse. */
    public void askForks() {
        long ts;
        synchronized (this) {
            lamport++;                 // règle 1 de Lamport : +1 avant d'envoyer
            ts = lamport;
            requests.put(id, ts);
        }
        System.out.println("[Lamport " + ts + "] Philosophe " + id + " diffuse sa demande");
        peers.broadcastRequest(id, ts);
    }

    /** Si j'ai mes deux jetons, je commence à manger. */
    public synchronized boolean tryStartEating() {
        if (requests.containsKey(id) && tokens.contains(leftFork()) && tokens.contains(rightFork())) {
            eating = true;
            return true;
        }
        return false;
    }

    /** Demande restée sans réponse : on la renvoie avec le MÊME horodatage (elle garde sa priorité). */
    public void retransmit() {
        Long ts;
        synchronized (this) {
            ts = requests.get(id);
        }
        if (ts != null) {
            peers.broadcastRequest(id, ts);
        }
        transferTokens(); // réessaie aussi les jetons dont l'envoi aurait échoué
    }

    /** Fin du repas : d'abord DONE (les autres oublient ma demande), PUIS les jetons. */
    public void finishEating() {
        long ts;
        synchronized (this) {
            eating = false;
            meals++;
            ts = requests.remove(id);
        }
        peers.broadcastDone(id, ts);
        transferTokens();
    }

    // ---------- Appelé par le contrôleur, quand un message arrive ----------

    public void receiveRequest(int from, long ts) {
        synchronized (this) {
            lamport = Math.max(lamport, ts) + 1;   // règle 2 de Lamport
            requests.put(from, ts);                // un doublon (retransmission) écrase la même valeur
        }
        transferTokens();
    }

    public void receiveToken(int fork) {
        synchronized (this) {
            tokens.add(fork);
        }
        System.out.println("Philosophe " + id + " reçoit le jeton de la fourchette " + fork);
        transferTokens(); // une demande plus ancienne est peut-être arrivée entre-temps
    }

    public void receiveDone(int from, long ts) {
        synchronized (this) {
            requests.remove(from, ts); // ne retire que si c'est bien cette demande-là
        }
    }

    // ---------- Transfert des jetons ----------

    /**
     * 1. Sous verrou : on choisit les jetons à donner et on les retire de notre état.
     * 2. Hors verrou : on les envoie.
     * Si on envoyait en tenant le verrou, deux philosophes qui s'envoient un message en même temps
     * s'attendraient l'un l'autre : un interblocage... dans notre propre code !
     */
    private void transferTokens() {
        for (Transfer t : chooseTokensToGive()) {
            if (peers.sendToken(t.to(), t.fork())) {
                System.out.println("Philosophe " + id + " donne le jeton de la fourchette " + t.fork()
                        + " au philosophe " + t.to());
            } else {
                synchronized (this) {
                    tokens.add(t.fork()); // échec : je garde le jeton, je réessaierai plus tard
                }
            }
        }
    }

    synchronized List<Transfer> chooseTokensToGive() {
        List<Transfer> result = new ArrayList<>();
        if (eating) {
            return result; // pendant le repas, on garde tout
        }
        for (int fork : new ArrayList<>(tokens)) {
            Integer best = oldestRequestFor(fork);
            if (best != null && best != id) {
                tokens.remove(fork); // retiré AVANT l'envoi : le jeton n'est jamais à deux endroits
                result.add(new Transfer(fork, best));
            }
        }
        return result;
    }

    /** Le philosophe dont la demande est la plus ancienne parmi ceux qui ont besoin de cette fourchette. */
    private Integer oldestRequestFor(int fork) {
        Integer best = null;
        for (Map.Entry<Integer, Long> r : requests.entrySet()) {
            int p = r.getKey();
            if (needs(p, fork) && (best == null || isBefore(r.getValue(), p, requests.get(best), best))) {
                best = p;
            }
        }
        return best;
    }

    /** Ordre total : horodatage d'abord, puis l'id pour départager les égalités. */
    static boolean isBefore(long ts1, int id1, long ts2, int id2) {
        return ts1 < ts2 || (ts1 == ts2 && id1 < id2);
    }

    private boolean needs(int philosopher, int fork) {
        return fork == philosopher || fork == philosopher % count + 1;
    }

    private int leftFork() {
        return id;
    }

    private int rightFork() {
        return id % count + 1;
    }

    // ---------- Observation (GET /tokens et tests) ----------

    public synchronized Map<String, Object> snapshot() {
        Map<String, Object> state = new HashMap<>();
        state.put("id", id);
        state.put("lamport", lamport);
        state.put("tokens", new HashSet<>(tokens));
        state.put("requests", new HashMap<>(requests));
        state.put("eating", eating);
        state.put("meals", meals);
        return state;
    }

    synchronized long lamport() {
        return lamport;
    }

    synchronized boolean hasToken(int fork) {
        return tokens.contains(fork);
    }

    synchronized boolean knowsRequestOf(int philosopher) {
        return requests.containsKey(philosopher);
    }
}
