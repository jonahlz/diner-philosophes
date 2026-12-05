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

    public ForkService(@Value("${philosophers.count}") int count,
                       @Value("${supervisor.processing-delay-ms:0}") long processingDelayMs) {
        this.count = count;
        this.owners = new int[count + 1]; // case 0 inutilisée, pour numéroter de 1 à N
        this.processingDelayMs = processingDelayMs;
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
