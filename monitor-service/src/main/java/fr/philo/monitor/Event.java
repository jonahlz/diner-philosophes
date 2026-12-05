package fr.philo.monitor;

public record Event(int philosopherId, String type, long clock) {
}