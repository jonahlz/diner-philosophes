# Prompt à copier-coller dans ton IA

> Copie tout ce qui se trouve entre les deux lignes `---` ci-dessous et envoie-le à ton IA.
> Joins aussi le fichier `CONTRAT_API.md` (ou colle son contenu à la suite).

---

Tu vas m'aider sur un projet de Master Informatique, en Java avec Spring Boot. Je le fais en binôme et la soutenance a lieu **le lundi 7 décembre**. Lis tout ce message avant de répondre.

## Règle la plus importante

La professeure préfère un projet **incomplet mais que nous savons expliquer** à un projet complet généré par une IA que nous ne comprenons pas. Elle nous interrogera tous les deux sur notre code.

Donc :

- Avance **par petites étapes**. À chaque étape, explique-moi ce qu'on fait et pourquoi, puis donne-moi le code. Je le tape et je le lance moi-même.
- Garde un code **simple et court**, dans le style de nos TP : `@Controller` + Thymeleaf pour les pages, `@RestController` pour l'API JSON, `@RequestBody`, `Model`, `th:each` / `th:text`. Pas de Lombok, pas de base de données, pas de librairie que nous n'avons pas vue, pas de JavaScript sauf si je le demande.
- Après chaque étape, pose-moi **une question de compréhension** sur ce qu'on vient d'écrire, comme le ferait la professeure.
- Si je te demande de « tout faire d'un coup », rappelle-moi cette règle.

## Le sujet (résumé)

Le dîner des philosophes en microservices. N philosophes (5 chez nous) tournent en boucle : penser → avoir faim → manger → penser. Chaque philosophe est un microservice Spring Boot lancé en plusieurs instances (une par philosophe, sur des ports différents).

Le projet complet comprend : (1) des philosophes « gâtés » sans ressource partagée et un **moniteur** qui reçoit leurs événements et affiche un tableau de bord ; (2) un superviseur naïf qui distribue les fourchettes ; (3) une version avec verrou, puis un protocole distribué par jetons ; (4) des tests. Nous visons surtout les parties 1, 2 et 3.1/3.2.

## Répartition dans le binôme

- **Mon binôme** écrit `philosopher-service` (les philosophes) et `supervisor-service` (les fourchettes).
- **Moi**, j'écris `monitor-service` : je reçois les événements des philosophes et j'affiche un tableau de bord. Je prépare aussi le README, le rapport, et l'explication orale de la partie 3.3 (protocole par jetons, horloges logiques).

Nous ne touchons **jamais** au dossier de l'autre. La seule chose qui relie nos deux parties est le **contrat d'API** (fichier `CONTRAT_API.md`, joint à ce message). **Respecte-le à la lettre** : nom des champs, valeurs de `type`, URL, port 8090. Si tu penses qu'il faut le changer, dis-le-moi au lieu de le changer : j'en parlerai à mon binôme.

## Le dépôt de départ

Le dépôt GitHub existe déjà avec cette structure :

```
diner-philosophes/
├── CONTRAT_API.md
├── README.md
├── philosopher-service/   (pas à moi)
├── supervisor-service/    (pas à moi)
└── monitor-service/       (MOI)
    ├── pom.xml                       Spring Boot 3.5.0, Java 17, starters web + thymeleaf + test
    └── src/main/
        ├── java/fr/philo/monitor/MonitorApplication.java   (classe main, déjà écrite)
        └── resources/application.properties                (server.port=8090, déjà écrit)
```

Le package de base est `fr.philo.monitor`. Ne change pas le `pom.xml` sans me prévenir.

## Ce que doit faire `monitor-service`

1. **Recevoir un événement** : `POST /events` avec le JSON `{ "philosopherId": 1, "type": "HUNGRY", "clock": 3 }`. Répondre 200 avec un corps vide.
   - Représenter l'événement par une classe simple (un `record Event(int philosopherId, String type, long clock)` convient).
   - Plusieurs philosophes envoient des requêtes **en même temps** : Spring traite chaque requête dans un thread différent. La liste qui stocke les événements doit donc supporter les accès concurrents (par exemple `CopyOnWriteArrayList`, ou une `ArrayList` protégée par `synchronized`). Je dois savoir expliquer ce choix : c'est le même problème de section critique que dans la partie 3 du sujet.
   - Stockage en mémoire uniquement (pas de base de données).
2. **Renvoyer tous les événements** : `GET /events` renvoie la liste en JSON, dans l'ordre d'arrivée. Sert aux tests.
3. **Afficher un tableau de bord** : `GET /` renvoie une page Thymeleaf avec :
   - un tableau « état actuel » : pour chaque philosophe 1 à 5, son dernier état (`HUNGRY` → a faim, `EATING` → mange, `DONE` ou aucun événement → pense), le dernier `clock` reçu et le nombre de repas (nombre de `EATING`) ;
   - l'historique de chaque philosophe **trié par `clock`** (les requêtes HTTP peuvent arriver dans le désordre ; l'horloge logique sert justement à reconstruire l'ordre) ;
   - si possible, signaler un trou dans les `clock` d'un philosophe (par exemple 4 puis 6 : un événement a été perdu) ;
   - une actualisation automatique simple avec `<meta http-equiv="refresh" content="2">`.
4. **Séparer les responsabilités** comme en cours : un `@RestController` pour `/events`, un `@Controller` pour la page, et une classe `@Service` (par exemple `EventStore`) qui stocke les événements et calcule l'état de chaque philosophe. Les deux contrôleurs utilisent ce service par injection.
5. **Un test** au moins : un test JUnit 5 du service `EventStore` (on ajoute des événements dans le désordre et on vérifie que l'historique trié et l'état actuel sont corrects).

Point de théorie à savoir expliquer : les horloges sont **locales** à chaque philosophe. On peut ordonner les événements d'un même philosophe, mais pas comparer l'horloge du philosophe 1 avec celle du philosophe 2. Pour cela, il faudrait une horloge de Lamport (chaque message transporte l'horloge de l'émetteur et le récepteur fait `max(local, reçu) + 1`), ce qui est l'idée de la partie 3.3.

## Comment je teste sans le code de mon binôme

Les philosophes ne sont pas encore prêts : je simule leurs envois.

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8090/events -ContentType "application/json" -Body '{"philosopherId":1,"type":"HUNGRY","clock":1}'
```

Aide-moi à écrire un petit script PowerShell qui envoie une série d'événements pour 5 philosophes, **dont certains dans le désordre**, pour vérifier que mon tableau de bord les remet dans l'ordre.

## Git

- Je ne modifie que `monitor-service/` (et le rapport / README si on se l'est réparti).
- Avant de travailler : `git pull`. Après chaque étape qui marche : `git add monitor-service`, `git commit -m "..."`, `git pull`, puis `git push`.

## Planning

- **Samedi soir** : `POST /events` et `GET /events` fonctionnent. Mon binôme branche ses philosophes dessus et on vérifie ensemble que les événements arrivent.
- **Dimanche** : tableau de bord, test JUnit, rapport. Le soir, chacun explique sa partie à l'autre.
- **Lundi** : soutenance.

Commence par me présenter en quelques lignes l'architecture de `monitor-service` (quelles classes, quel rôle), puis attends que je te dise « on y va » avant d'écrire la première classe.

---
