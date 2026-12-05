# Le dîner des philosophes en microservices

Projet Master Informatique — Spring Boot.

## Structure du dépôt

```
diner-philosophes/
├── CONTRAT_API.md        ← format des messages entre services (à lire en premier)
├── philosopher-service/  ← un philosophe (lancé en 5 instances)
├── supervisor-service/   ← gère les fourchettes (parties 2 et 3)
└── monitor-service/      ← reçoit les événements, tableau de bord
```

Chaque dossier est un projet Spring Boot **indépendant** (son propre `pom.xml`).
Chacun travaille dans son dossier : pas de conflit Git possible.

## Prérequis

- Java 17 ou plus
- Maven 3.9 ou plus (ou l'IDE : Eclipse/STS, IntelliJ)

## Lancer les services

Chaque commande dans un terminal différent, depuis le dossier du service.

Moniteur (port 8090) :

```
cd monitor-service
mvn spring-boot:run
```

Superviseur (port 8080) :

```
cd supervisor-service
mvn spring-boot:run
```

Philosophes (un terminal par philosophe) :

```
cd philosopher-service
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081 --philosopher.id=1"
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8082 --philosopher.id=2"
...
```

Tableau de bord : http://localhost:8090/

## Avancement

| Partie du sujet | État |
|-----------------|------|
| 1. Philosophes gâtés + moniteur | à faire |
| 2. Superviseur naïf + failles | à faire |
| 3.1 / 3.2 Sans verrou / avec verrou | à faire |
| 3.3 Protocole par jetons | conception (présentée à l'oral) |
| 4. Tests | à faire |
