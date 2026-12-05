# Contrat d'API entre les services

Ce fichier est **la seule chose qui relie** le travail des deux membres du binôme.
On ne le modifie qu'après en avoir parlé ensemble.

## 1. Ports

| Service              | Port            | Responsable  |
|----------------------|-----------------|--------------|
| `supervisor-service` | 8080            | Étudiant A   |
| `philosopher-service`| 8081 à 8085 (une instance par philosophe, id 1 à 5) | Étudiant A |
| `monitor-service`    | 8090            | Étudiant B   |

## 2. Un événement

Un philosophe envoie un événement au moniteur **à chaque changement d'état**.

```json
{ "philosopherId": 1, "type": "HUNGRY", "clock": 3 }
```

| Champ           | Type Java | Signification |
|-----------------|-----------|---------------|
| `philosopherId` | `int`     | Numéro du philosophe, de 1 à 5 |
| `type`          | `String`  | `"HUNGRY"`, `"EATING"` ou `"DONE"` (exactement ces trois valeurs, en majuscules) |
| `clock`         | `long`    | Horloge logique **locale** au philosophe (voir ci-dessous) |

Signification des types :

- `HUNGRY` : le philosophe a fini de penser et veut manger.
- `EATING` : il a obtenu ce qu'il fallait et commence à manger.
- `DONE`   : il a fini de manger ; il retourne penser.

Avant d'avoir reçu le moindre événement d'un philosophe, le moniteur le considère comme « en train de penser ».

### Règle de l'horloge logique

- Chaque philosophe possède son propre compteur, qui commence à 0.
- Juste **avant** d'envoyer un événement, il incrémente son compteur et met la nouvelle valeur dans `clock`.
- Donc, pour un même philosophe, les valeurs de `clock` sont 1, 2, 3, 4… sans trou.

Conséquences pour le moniteur :

- Les requêtes HTTP peuvent arriver dans le désordre : le moniteur reconstruit l'historique **d'un philosophe** en triant ses événements par `clock`.
- S'il manque une valeur (par exemple 4 puis 6), un événement a été perdu : le moniteur peut le signaler.
- Les horloges de deux philosophes différents **ne sont pas comparables** (ce sont des compteurs locaux indépendants). C'est un point à savoir expliquer en soutenance.

## 3. Ce que le moniteur expose

| Méthode | URL            | Corps / réponse |
|---------|----------------|-----------------|
| `POST`  | `/events`      | Reçoit un événement (JSON ci-dessus). Répond `200 OK` avec un corps vide. |
| `GET`   | `/events`      | Renvoie en JSON la liste de tous les événements reçus, dans l'ordre d'arrivée. Sert aux tests. |
| `GET`   | `/`            | Tableau de bord HTML (Thymeleaf) : état actuel de chaque philosophe + historique. |

Le moniteur reçoit des requêtes de plusieurs philosophes **en même temps** (plusieurs threads) :
la liste où il stocke les événements doit supporter les accès concurrents.

## 4. Ce que fait le philosophe si le moniteur est éteint

Le philosophe attrape l'erreur, l'affiche dans sa console et **continue** sa boucle.
Le moniteur peut donc être démarré avant ou après les philosophes.

## 5. Ce que le superviseur expose (pour information, ne concerne pas le moniteur)

Fourchettes numérotées de 1 à 5. Le philosophe `i` utilise les fourchettes `i` et `i+1` (le 5 utilise 5 et 1).

| Méthode | URL                                        | Réponse |
|---------|--------------------------------------------|---------|
| `GET`   | `/forks`                                   | `[0, 3, 0, 0, 1]` : détenteur de chaque fourchette (0 = libre) |
| `GET`   | `/forks/{fork}`                            | `true` si la fourchette est libre |
| `POST`  | `/forks/{fork}/take?philosopherId={id}`    | `true` si obtenue, `false` sinon |
| `POST`  | `/forks/{fork}/release?philosopherId={id}` | `200` |
| `POST`  | `/forks/take-both?philosopherId={id}`      | Partie 3 : `true` si les **deux** fourchettes sont obtenues, sinon `false` (rien n'est réservé) |
| `POST`  | `/forks/release-both?philosopherId={id}`   | Partie 3 : `200` ; seul le détenteur libère ses fourchettes |

## 5 bis. Entre philosophes (partie 3.3, mode `tokens`, pour information)

Le philosophe `j` écoute sur le port `8080 + j`.

| Méthode | URL                              | Signification |
|---------|----------------------------------|---------------|
| `POST`  | `/tokens/request?from={id}&ts={ts}` | demande horodatée (horloge de Lamport) |
| `POST`  | `/tokens/give?fork={fork}`       | on lui donne le jeton de cette fourchette |
| `POST`  | `/tokens/done?from={id}&ts={ts}` | la demande `(id, ts)` est terminée |
| `GET`   | `/tokens`                        | état : horloge, jetons détenus, demandes connues, repas |

Les événements envoyés au moniteur ne changent pas : même format, même horloge locale sans trou.

## 6. Tester le moniteur sans les philosophes

PowerShell (Windows) :

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8090/events -ContentType "application/json" -Body '{"philosopherId":1,"type":"HUNGRY","clock":1}'
```

```powershell
Invoke-RestMethod -Uri http://localhost:8090/events
```

curl (macOS / Linux / Git Bash) :

```bash
curl -X POST http://localhost:8090/events -H "Content-Type: application/json" -d '{"philosopherId":1,"type":"HUNGRY","clock":1}'
```
