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
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081 --philosopher.id=1"
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8082 --philosopher.id=2"
...
```

Options utiles (à ajouter dans `-Dspring-boot.run.arguments=...`) :

- `--philosopher.mode=spoiled` : partie 1, philosophes gâtés (pas de superviseur) ;
- `--philosopher.delay-between-forks-ms=2000` : provoque facilement l'interblocage (partie 2) ;
- `--philosopher.mode=both` : partie 3, les deux fourchettes demandées en une seule requête ;
- `--philosopher.mode=tokens` : partie 3.3, protocole par jetons **sans superviseur** (lancer les 5 philosophes ; état visible sur http://localhost:8081/tokens, etc.) ;
- `--philosopher.mode=graph` : partie 5, le philosophe sert de Master ou de Worker (voir [PARTIE_5.md](PARTIE_5.md)).

Côté superviseur (partie 3) : `mvn spring-boot:run "-Dspring-boot.run.arguments=--supervisor.lock=false"`
lance la version **sans verrou** (3.1). Par défaut, le verrou est activé (3.2).

Tableau de bord : http://localhost:8090/

## Avancement

| Partie du sujet | État |
|-----------------|------|
| 1. Philosophes gâtés + moniteur | fait — philosophes `--philosopher.mode=spoiled`, tableau de bord sur http://localhost:8090/ |
| 2. Superviseur naïf + failles | fait — failles prouvées dans `supervisor-service/.../ForkServiceTest.java` |
| 3.1 / 3.2 Sans verrou / avec verrou | fait — `supervisor.lock=false/true`, prouvé dans `supervisor-service/.../SectionCritiqueTest.java` |
| 3.3 Protocole par jetons | fait — mode `tokens`, voir [CONCEPTION_3.3.md](CONCEPTION_3.3.md) |
| 3.4 ZooKeeper | comparaison décrite dans [CONCEPTION_3.3.md](CONCEPTION_3.3.md) (non implémentée) |
| 4. Tests | fait — unitaires (JUnit 5, Mockito, MockRestServiceServer), concurrence (threads + `CountDownLatch`, `TokenSimulationTest`), intégration HTTP (`SupervisorHttpIntegrationTest`, `TokenHttpIntegrationTest`), résilience (service injoignable, service trop lent : `SlowServiceResilienceTest`) |
| 5. Master–Worker sur graphe | fait — degrés et accessibilité, relance des tâches, mesures : voir [PARTIE_5.md](PARTIE_5.md) |
| 6. DevOps | CI GitHub Actions faite (voir ci-dessous) ; Docker / Kafka / Kubernetes non réalisés (choix) |

Lancer les tests d'un service : `mvn test` depuis son dossier.

## Intégration continue

À chaque push sur `main`, GitHub Actions lance `mvn test` sur les 3 services
(fichier `.github/workflows/ci.yml`). Résultats dans l'onglet **Actions** du dépôt.
