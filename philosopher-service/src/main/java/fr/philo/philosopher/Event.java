package fr.philo.philosopher;

/**
 * Un événement envoyé au moniteur (voir CONTRAT_API.md).
 * Un record Java génère tout seul le constructeur, les accesseurs, equals et toString.
 * Spring (Jackson) le transforme en JSON : {"philosopherId":1,"type":"HUNGRY","clock":3}
 */
public record Event(int philosopherId, String type, long clock) {
}
