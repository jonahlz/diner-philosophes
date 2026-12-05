package fr.philo.philosopher;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Vérifie la numérotation des fourchettes autour de la table (5 philosophes). */
class PhilosopherForksTest {

    @Test
    void chaquePhilosopheUtiliseSaFourchetteEtCelleDeSonVoisin() {
        assertEquals(1, Philosopher.leftFork(1));
        assertEquals(2, Philosopher.rightFork(1, 5));
        assertEquals(4, Philosopher.rightFork(3, 5));
    }

    @Test
    void leDernierPhilosopheRevientALaFourchette1() {
        assertEquals(5, Philosopher.leftFork(5));
        assertEquals(1, Philosopher.rightFork(5, 5)); // la table est ronde
    }
}
