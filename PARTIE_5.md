# Partie 5 — Architecture Master–Worker sur un graphe

Code : `philosopher-service`, package `fr.philo.philosopher.graph`. Un philosophe lancé en mode `graph`
ne dîne pas : il peut servir de **Master** (il lance un calcul) ou de **Worker** (il reçoit des tâches).

| Fichier | Rôle |
|---|---|
| `GraphModel.java` | les données échangées en JSON : arête, graphe, tâches, résultats |
| `GraphAlgorithms.java` | les calculs, sans réseau : découpage, degrés, parcours local, versions séquentielles |
| `WorkerController.java` | côté Worker : `POST /worker/degrees` et `POST /worker/reach` |
| `MasterService.java` | côté Master : découpe, envoie en parallèle, relance les tâches, fusionne |
| `MasterController.java` | lancer un calcul depuis le navigateur : `/master/degrees`, `/master/reach`, `/master/benchmark` |

## 1. Architecture

```
                        ┌──────────── Worker (philosophe 2, port 8082)
 Master                 │
 (philosophe 1)  ──HTTP─┼──────────── Worker (philosophe 3, port 8083)
 découpe, distribue,    │
 relance, fusionne      ├──────────── Worker (philosophe 4, port 8084)
                        └──────────── Worker (philosophe 5, port 8085)
```

- Le Master envoie les tâches **en même temps** (un thread par tâche, `ExecutorService`), puis attend toutes les réponses.
- Les Workers sont **sans état** : toute l'information nécessaire est dans la tâche. N'importe quel Worker peut donc traiter n'importe quelle tâche.

## 2. Partitionnement

Le nœud `v` appartient au Worker `v modulo W` (W = nombre de Workers).
C'est simple, et chaque Worker reçoit à peu près le même nombre de nœuds (sur un graphe aléatoire).

**Ce qui est envoyé au Worker k (degrés)** : la liste de ses nœuds et les arêtes qui touchent au moins un de ses nœuds.

## 3. Calcul des degrés et doubles comptages

Une arête `(u, v)` dont les extrémités appartiennent à deux Workers différents est envoyée **aux deux**.
Règle : **chaque Worker ne compte que les extrémités dont il est propriétaire.**
- le Worker de `u` ajoute 1 au degré de `u` (et ignore `v`) ;
- le Worker de `v` ajoute 1 au degré de `v` (et ignore `u`).

Chaque extrémité est donc comptée exactement une fois. Comme les partitions sont disjointes,
le Master fusionne simplement les résultats (`putAll`), sans addition.
Vérification : la somme des degrés vaut `2 × nombre d'arêtes` (testé).

## 4. Pannes et retards

- **Délai** : le Master attend au plus `graph.worker-timeout-ms` (5 s par défaut) la réponse d'un Worker.
- **Relance** : si un Worker est éteint ou trop lent, la tâche est renvoyée au Worker suivant,
  et si plus aucun ne répond, le Master la calcule lui-même.
- **Pourquoi c'est correct** : une tâche est une fonction pure (même entrée, même résultat) et le Master ne garde
  qu'**un** résultat par tâche. Une réponse tardive est abandonnée ; si elle arrivait quand même, elle serait identique.
  Le résultat final ne peut donc être ni faux, ni compté deux fois.

## 5. Accessibilité (graphe orienté) : y a-t-il un chemin de s vers t ?

Parcours en largeur **par tours** :
1. Chaque Worker reçoit sa partition (ses nœuds + les arcs qui en partent) et la partie de la **frontière** qui lui appartient.
2. Il fait un parcours **local** : il avance tant qu'il reste dans sa partition ; un nœud d'une autre partition est noté comme atteint mais pas exploré.
3. Le Master réunit les nœuds atteints ; ceux qui sont nouveaux forment la frontière du tour suivant.
4. Arrêt dès que `t` est atteint, ou quand aucun nœud nouveau n'apparaît (alors `t` n'est pas accessible).

Le nombre de tours dépend du nombre de fois où le chemin **change de partition**, pas de sa longueur.

## 6. Performances mesurées

Machine de développement, Master et 3 Workers sur le même PC (`MasterWorkerIntegrationTest.mesuresDePerformance`) :

| Nœuds | Arêtes | 0 Worker (séquentiel) | 1 Worker | 2 Workers | 3 Workers |
|---|---|---|---|---|---|
| 10 000 | 50 000 | 10 ms | 94 ms | 46 ms | 41 ms |
| 100 000 | 500 000 | 99 ms | 289 ms | 229 ms | 266 ms |

(Les valeurs varient d'une exécution à l'autre ; l'ordre de grandeur reste le même.)

**Analyse** :
- Ajouter des Workers fait baisser le temps distribué (94 → 41 ms) : le travail est bien parallélisé.
- Mais le calcul **séquentiel reste le plus rapide**. Calculer un degré est très peu coûteux (on parcourt les arêtes une fois) ;
  envoyer 500 000 arêtes en JSON par HTTP coûte beaucoup plus que le calcul lui-même.
- C'est la **loi d'Amdahl** et le **coût de communication** : le gain du parallélisme est limité par la partie non parallèle
  (découpage, conversion JSON, fusion par le Master) et par le temps de transfert.
- Ici, tous les Workers partagent le même processeur : sur de vraies machines séparées, le calcul serait vraiment parallèle,
  mais le transfert réseau serait plus lent.
- Le Master-Worker devient intéressant quand **le calcul par donnée est coûteux** (ou quand le graphe ne tient pas dans
  la mémoire d'une seule machine), pas pour un calcul aussi léger que les degrés.

## 7. Limites

- Le graphe est renvoyé aux Workers à chaque calcul (et, pour l'accessibilité, à chaque tour) : un vrai système garderait les partitions chez les Workers.
- Le Master est un point unique de défaillance (s'il tombe, le calcul est perdu).
- Le partitionnement modulo ne tient pas compte de la structure du graphe : beaucoup d'arêtes sont « à cheval », donc envoyées deux fois.

## 8. Démonstration

Lancer 5 philosophes en mode `graph` (le 1 sert de Master, les 2 à 5 de Workers), depuis `philosopher-service` :

```powershell
1..5 | ForEach-Object { Start-Process powershell -WorkingDirectory (Get-Location) -ArgumentList "-NoExit", "-Command", "mvn spring-boot:run '-Dspring-boot.run.arguments=--server.port=$(8080+$_) --philosopher.id=$_ --philosopher.mode=graph'" }
```

Puis ouvrir dans le navigateur :
- http://localhost:8081/master/degrees?nodes=10000&edges=50000
- http://localhost:8081/master/reach?nodes=2000&edges=2600&from=0&to=7
- http://localhost:8081/master/benchmark?nodes=100000&edges=500000

Pour montrer la relance : fermer la fenêtre d'un Worker, puis relancer un calcul : la console du Master affiche
« indisponible … on la relance ailleurs » et le résultat reste `"correct": true`.
