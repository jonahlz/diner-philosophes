# Le dîner des philosophes en microservices

Projet Master Informatique — Spring Boot.

## Structure du dépôt

```
diner-philosophes/
├── RAPPORT.pdf           ← rapport technique du projet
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
- `--philosopher.mode=graph` : partie 5, le philosophe sert de Master ou de Worker. Lancer les 5 philosophes dans ce mode (le 1 est le Master, les 2 à 5 les Workers), puis ouvrir
  http://localhost:8081/master/degrees?nodes=10000&edges=50000,
  http://localhost:8081/master/reach?nodes=2000&edges=2600&from=0&to=7 ou
  http://localhost:8081/master/benchmark?nodes=100000&edges=500000.

Côté superviseur (partie 3) : `mvn spring-boot:run "-Dspring-boot.run.arguments=--supervisor.lock=false"`
lance la version **sans verrou** (3.1). Par défaut, le verrou est activé (3.2).

Tableau de bord : http://localhost:8090/

Nombre de philosophes : `--philosophers.count=N` (5 par défaut), à donner **à tous les services**
(moniteur, superviseur et chaque philosophe). Le philosophe j écoute sur le port 8080 + j :
au-delà de 9, le port 8090 du moniteur est pris, il faut alors changer `--peers.base-port`.

## Lancer depuis Eclipse

**Importer (une seule fois)** : *File → Import… → Maven → Existing Maven Projects*,
choisir le dossier `diner-philosophes`, cocher les 3 projets, *Finish*.

**Moniteur et superviseur** : clic droit sur `MonitorApplication.java` / `SupervisorApplication.java`
→ *Run As → Java Application* (ou *Spring Boot App* avec STS).

**Un philosophe = une configuration** (*Run → Run Configurations… → Java Application → New Configuration*) :

| Champ | Valeur |
|---|---|
| Name | `Philosophe 1` |
| Project | `philosopher-service` |
| Main class | `fr.philo.philosopher.PhilosopherApplication` |
| Arguments → Program arguments | `--server.port=8081 --philosopher.id=1` (+ `--philosopher.mode=...` si besoin) |

Puis clic droit sur la configuration → *Duplicate*, et changer le nom, le port et l'id pour les philosophes 2 à 5.
Les *Program arguments* remplacent `-Dspring-boot.run.arguments=...` : toutes les options de ce README s'y écrivent.

**Tout lancer d'un clic : Launch Group**

1. *Run Configurations…* → clic droit sur *Launch Group* → *New Configuration*, nom : `Dîner complet`.
2. *Add…* dans cet ordre : moniteur, superviseur, Philosophe 1 à 5.
3. Pour le moniteur et le superviseur, *Post launch action* = *Delay* (quelques secondes),
   pour qu'ils soient prêts avant les philosophes.
4. *Run → Dîner complet*.

On peut créer un groupe par mode (par exemple `Dîner tokens` sans superviseur, `Master–Worker` en mode `graph`).
Chaque service a sa console (bouton *Display Selected Console*) ; pour tout arrêter :
vue *Debug* → clic droit → *Terminate/Disconnect All*.

## Avancement

| Partie du sujet | État |
|-----------------|------|
| 1. Philosophes gâtés + moniteur | fait — philosophes `--philosopher.mode=spoiled`, tableau de bord sur http://localhost:8090/ |
| 2. Superviseur naïf + failles | fait — failles prouvées dans `supervisor-service/.../ForkServiceTest.java` |
| 3.1 / 3.2 Sans verrou / avec verrou | fait — `supervisor.lock=false/true`, prouvé dans `supervisor-service/.../SectionCritiqueTest.java` |
| 3.3 Protocole par jetons | fait — mode `tokens` |
| 3.4 ZooKeeper | conception et comparaison décrites dans le rapport (non implémentée) |
| 4. Tests | fait — unitaires (JUnit 5, Mockito, MockRestServiceServer), concurrence (threads + `CountDownLatch`, `TokenSimulationTest`), intégration HTTP (`SupervisorHttpIntegrationTest`, `TokenHttpIntegrationTest`), résilience (service injoignable, service trop lent : `SlowServiceResilienceTest`) |
| 5. Master–Worker sur graphe | fait — degrés et accessibilité, relance des tâches, mesures de performance (voir le rapport) |
| 6. DevOps | CI GitHub Actions faite (voir ci-dessous) ; Docker / Kafka / Kubernetes non réalisés (choix) |

Lancer les tests d'un service : `mvn test` depuis son dossier.

## Intégration continue

À chaque push sur `main`, GitHub Actions lance `mvn test` sur les 3 services
(fichier `.github/workflows/ci.yml`). Résultats dans l'onglet **Actions** du dépôt.
