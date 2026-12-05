package fr.philo.supervisor;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Partie 2 : gestion NAÏVE des fourchettes.
 *
 * Le superviseur se contente de :
 *  - donner une fourchette si elle est libre ;
 *  - accepter qu'on la rende.
 * Il ne vérifie rien d'autre (volontairement) : les failles sont listées dans ForkServiceTest.
 *
 * Fourchettes numérotées de 1 à N. owners[f] = numéro du philosophe qui tient f, ou 0 si libre.
 */
@Service
public class ForkService {

    private final int count;
    private final int[] owners;

    /**
     * Temps de traitement simulé entre « je lis » et « j'écris » (0 par défaut).
     * Les tests le mettent à 50 ms pour rendre le problème de concurrence visible à coup sûr.
     */
    private final long processingDelayMs;

    /** Partie 3 : true = section critique protégée par un verrou (3.2), false = sans verrou (3.1). */
    private final boolean useLock;

    public ForkService(@Value("${philosophers.count}") int count,
                       @Value("${supervisor.processing-delay-ms:0}") long processingDelayMs,
                       @Value("${supervisor.lock:true}") boolean useLock) {
        this.count = count;
        this.owners = new int[count + 1]; // case 0 inutilisée, pour numéroter de 1 à N
        this.processingDelayMs = processingDelayMs;
        this.useLock = useLock;
    }

    public boolean isFree(int fork) {
        checkFork(fork);
        return owners[fork] == 0;
    }

    /**
     * Donne la fourchette au philosophe si elle est libre.
     *
     * FAILLE : « lire » (ligne 1) et « écrire » (ligne 2) ne sont pas atomiques.
     * Spring traite chaque requête HTTP dans un thread différent : deux threads peuvent
     * lire « libre » en même temps, puis écrire tous les deux. Les deux philosophes
     * croient alors tenir la même fourchette.
     */
    public boolean take(int fork, int philosopherId) {
        checkFork(fork);
        if (owners[fork] == 0) {               // 1. lire
            simulateProcessing();
            owners[fork] = philosopherId;      // 2. écrire
            System.out.println("Fourchette " + fork + " donnée au philosophe " + philosopherId);
            return true;
        }
        return false;
    }

    /**
     * Libère la fourchette.
     * FAILLE : on ne vérifie pas que c'est bien son détenteur qui la rend.
     */
    public void release(int fork, int philosopherId) {
        checkFork(fork);
        owners[fork] = 0;
        System.out.println("Fourchette " + fork + " rendue par le philosophe " + philosopherId);
    }

    // ---------- Partie 3 : le philosophe demande ses DEUX fourchettes en une seule requête ----------

    /**
     * Donne les fourchettes i et i+1 au philosophe i, seulement si les DEUX sont libres.
     * Sinon on refuse et on ne réserve rien : personne ne garde une fourchette en attendant l'autre,
     * donc plus d'interblocage.
     *
     * Avec verrou (3.2) : « vérifier puis réserver » est une section critique.
     * synchronized (this) garantit qu'un seul thread à la fois l'exécute : les autres attendent leur tour.
     */
    public boolean takeBoth(int philosopherId) {
        if (useLock) {
            synchronized (this) {
                return checkAndReserveBoth(philosopherId);
            }
        }
        return checkAndReserveBoth(philosopherId); // 3.1 : même code, mais sans protection
    }

    /** Rend les deux fourchettes. Seul leur détenteur peut les rendre. */
    public void releaseBoth(int philosopherId) {
        if (useLock) {
            synchronized (this) {
                releaseIfOwner(philosopherId);
            }
        } else {
            releaseIfOwner(philosopherId);
        }
    }

    /** La section critique : lit l'état partagé (owners) puis le modifie. */
    private boolean checkAndReserveBoth(int philosopherId) {
        int left = leftFork(philosopherId);
        int right = rightFork(philosopherId);
        if (owners[left] == 0 && owners[right] == 0) {   // 1. vérifier F_i et F_i+1
            simulateProcessing();
            owners[left] = philosopherId;                 // 2. réserver les deux
            owners[right] = philosopherId;
            System.out.println("Fourchettes " + left + " et " + right + " données au philosophe " + philosopherId);
            return true;
        }
        return false;                                     // sinon : refuser
    }

    private void releaseIfOwner(int philosopherId) {
        int left = leftFork(philosopherId);
        int right = rightFork(philosopherId);
        if (owners[left] == philosopherId) {
            owners[left] = 0;
        }
        if (owners[right] == philosopherId) {
            owners[right] = 0;
        }
        System.out.println("Fourchettes " + left + " et " + right + " rendues par le philosophe " + philosopherId);
    }

    private int leftFork(int philosopherId) {
        checkFork(philosopherId); // le philosophe i existe si la fourchette i existe
        return philosopherId;
    }

    private int rightFork(int philosopherId) {
        return philosopherId % count + 1; // 5 -> 1 : la table est ronde
    }

    /** État de toutes les fourchettes (index 0 = fourchette 1), pour l'observation. */
    public List<Integer> owners() {
        List<Integer> result = new ArrayList<>();
        for (int f = 1; f <= count; f++) {
            result.add(owners[f]);
        }
        return result;
    }

    private void checkFork(int fork) {
        if (fork < 1 || fork > count) {
            throw new IllegalArgumentException("Fourchette inconnue : " + fork);
        }
    }

    private void simulateProcessing() {
        if (processingDelayMs > 0) {
            try {
                Thread.sleep(processingDelayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
