# Partie 3.3 — Protocole distribué par jetons

Ce document décrit le protocole (pour le rapport et la soutenance). Il est **implémenté** dans `philosopher-service` :

| Fichier | Rôle |
|---|---|
| `TokenProtocol.java` | toute la logique : horloge de Lamport, file des demandes, jetons, règle de transfert |
| `Peers.java` | interface « parler aux autres philosophes » (permet de tester sans HTTP) |
| `PeerClient.java` | implémentation HTTP de `Peers` (RestTemplate) |
| `TokenController.java` | reçoit les messages : `POST /tokens/request`, `/tokens/give`, `/tokens/done` ; `GET /tokens` montre l'état |
| `Philosopher.java` | mode `tokens` : demande, attend ses deux jetons (retransmission toutes les 2 s), mange, rend |

Tests : `TokenProtocolTest` (unitaires), `TokenSimulationTest` (5 philosophes concurrents, 20 repas chacun),
`TokenHttpIntegrationTest` (3 vrais microservices qui s'échangent les jetons par HTTP).

Non implémenté (décrit seulement) : le numéro de transfert des jetons (section 9) et ZooKeeper (section 11).

## 1. Ce qui change par rapport à la partie 3.2

| | Partie 3.2 (superviseur) | Partie 3.3 (jetons) |
|---|---|---|
| Qui décide ? | un superviseur central | les philosophes entre eux |
| Où est l'état des fourchettes ? | le tableau `owners` du superviseur | chaque fourchette est un **jeton** qui voyage d'un philosophe à l'autre |
| Section critique protégée par | `synchronized` (un seul processus) | un protocole de messages (plusieurs processus) |
| Si le centre tombe | plus personne ne mange (point unique de défaillance) | il n'y a pas de centre |

`synchronized` ne fonctionne **qu'à l'intérieur d'une JVM**. Avec 5 microservices, il n'y a pas de mémoire commune : il faut se coordonner par messages.

## 2. Règles de base

- **Fourchette = jeton.** Il existe exactement un jeton par fourchette. Au départ, le philosophe `Pi` détient le jeton de `Fi`.
- **Règle d'attribution** : le philosophe `Pi` reçoit les fourchettes `Fi` et `F(i mod N)+1` (comme dans les parties 2 et 3).
  Le protocole ne dépend pas de ce choix : une demande porte sur un **ensemble** de jetons, il marcherait avec deux fourchettes quelconques.
- **Manger** : un philosophe ne mange que s'il détient ses **deux** jetons. Comme chaque jeton est unique, deux philosophes ne peuvent jamais utiliser la même fourchette en même temps : c'est l'**exclusion mutuelle**.

## 3. Horloge de Lamport

Chaque philosophe a un compteur `clock`.

1. **Avant d'envoyer** un message : `clock = clock + 1`, et on met `clock` dans le message.
2. **À la réception** d'un message portant `ts` : `clock = max(clock, ts) + 1`.

Différence avec la partie 1 : là-bas, l'horloge était seulement **locale** (règle 1). La règle 2 la synchronise : si un message B est envoyé *après* avoir reçu A, alors `ts(B) > ts(A)`. Les horodatages respectent donc la **causalité**.

**Ordre total des demandes** : une demande est un couple `(ts, id)`.
`A` passe avant `B` si `A.ts < B.ts`, ou si `A.ts == B.ts` et `A.id < B.id`.
L'identifiant départage les égalités : **deux demandes ne sont jamais ex æquo**, tout le monde les classe dans le même ordre.

## 4. Messages (requêtes HTTP POST entre philosophes)

| Message | Contenu | Envoyé à |
|---|---|---|
| `REQUEST` | id du demandeur, `ts`, fourchettes voulues | tous les autres (diffusion) |
| `TOKEN` | numéro de la fourchette | un seul philosophe |
| `DONE` | id, `ts` de la demande terminée | tous les autres |

Chaque philosophe garde une **file des demandes** reçues, triée par `(ts, id)`.

## 5. L'algorithme

**Avoir faim** : `Pi` incrémente son horloge, diffuse `REQUEST(ts, i, {Fi, Fi+1})` et ajoute sa propre demande à sa file.

**Règle de transfert** (appliquée par chaque philosophe qui détient un jeton `Tf` et **ne mange pas**) :
> Je donne `Tf` à la demande **la plus prioritaire** de ma file qui a besoin de `f`,
> sauf si c'est ma propre demande.

Conséquence importante : un philosophe qui détient `Tf` et attend son second jeton **rend `Tf`** si une demande plus ancienne que la sienne en a besoin. Personne ne peut garder une fourchette en bloquant un plus prioritaire.

**Manger** : dès qu'il a ses deux jetons, il mange (les demandes reçues pendant le repas sont mémorisées, pas servies).

**Fin du repas** : il diffuse `DONE` (chacun retire sa demande de la file), puis applique la règle de transfert à chacun de ses jetons.

## 6. Exemple de trace (P1 et P2 se disputent F2)

Au départ : P1 a T1, P2 a T2, P3 a T3.

```
P1 : faim, diffuse REQUEST(ts=1, id=1, {F1,F2})
P2 : faim, diffuse REQUEST(ts=1, id=2, {F2,F3})     (en même temps)

P2 reçoit la demande de P1 : (1,1) passe avant (1,2)
   -> P2 ne mange pas : il donne T2 à P1           (il rend une fourchette qu'il détenait !)
P3 reçoit la demande de P2 : P3 pense
   -> il donne T3 à P2

P1 a T1 et T2 -> MANGE
P2 a T3, attend T2

P1 a fini : diffuse DONE, puis donne T2 à P2 (seule demande en attente sur F2)
P2 a T2 et T3 -> MANGE
```

## 7. Pourquoi il n'y a pas d'interblocage

Prenons la demande `R` la plus ancienne de tout le système (le plus petit `(ts, id)`).
Tout détenteur d'un jeton dont `R` a besoin :
- soit ne mange pas : il donne le jeton à `R` (personne n'est plus prioritaire) ;
- soit mange : il finit en temps fini, puis donne le jeton à `R`.

Donc `R` finit par obtenir ses deux jetons et mange. Puis la suivante devient la plus ancienne, etc.
L'**attente circulaire** est impossible : dans un cycle, il faudrait que chacun attende quelqu'un de plus prioritaire que lui, ce qui est impossible avec un ordre total (on ne peut pas avoir A < B < C < A).

## 8. Pourquoi il n'y a pas de famine (équité)

Quand `Pi` diffuse sa demande avec `ts`, tous ceux qui la reçoivent font `clock = max(clock, ts) + 1`.
Leurs **prochaines** demandes auront donc un `ts` plus grand : elles passeront **après** celle de `Pi`.
Seules les demandes envoyées **avant** d'avoir reçu celle de `Pi` peuvent la doubler : chaque autre philosophe la double donc au plus une fois.
Tant que les messages finissent par arriver (grâce à la retransmission), l'attente de `Pi` est **bornée** (au plus N−1 repas des autres) : c'est un ordre « premier arrivé, premier servi » au sens de Lamport.

## 9. Demandes simultanées, délais et retransmission

- **Plusieurs requêtes HTTP en même temps** : un philosophe reçoit des messages sur plusieurs threads Tomcat. Sa file, ses jetons et son horloge sont partagés entre ces threads : on les protège par `synchronized`, exactement comme le superviseur en 3.2. (En partie 1, l'horloge n'avait pas besoin de verrou : un seul thread la modifiait. Ici, plusieurs threads la modifient.)
- **Message perdu ou délai** : si une demande reste sans réponse après un délai, on la **rediffuse avec le même `ts`**. Elle garde sa priorité. Les receveurs ignorent les doublons (même `id` et même `ts`).
- **Jeton en transit** : on retire le jeton de son état **avant** de l'envoyer. Si l'envoi échoue (pas de réponse HTTP 200), on le remet dans son état et on réessaiera plus tard (codé). Cas limite : si le receveur a bien reçu le jeton mais que sa réponse s'est perdue, on le renverrait une seconde fois. Pour qu'un renvoi ne crée pas deux jetons, il faudrait que chaque jeton porte un numéro de transfert, et que le receveur ignore un numéro déjà vu (non codé).
- **Aucun message envoyé en tenant le verrou** : on décide sous `synchronized`, puis on envoie après l'avoir relâché. Sinon, deux philosophes qui s'envoient un message en même temps attendraient chacun le verrou de l'autre : un interblocage dans notre propre code.

## 10. Limites

- **Panne d'un philosophe qui détient un jeton** : le jeton disparaît avec lui, et ses voisins ne mangent plus jamais. Le régénérer est difficile : il faudrait être **sûr** qu'il est mort et pas seulement lent (sinon deux jetons pour la même fourchette). C'est exactement ce que résout un outil comme ZooKeeper.
- **Coût en messages** : par repas, N−1 `REQUEST` + N−1 `DONE` + au plus 2 `TOKEN`, soit 2(N−1) + 2 messages. La partie 3.2 n'en demandait que 2 (take + release), mais avec un point central.
- **Diffusion à tous** : chaque philosophe doit connaître l'adresse de tous les autres.

## 11. Partie 3.4 — Comparaison avec ZooKeeper (non implémentée)

Idée : un verrou distribué ZooKeeper par fourchette (`/forks/1` … `/forks/5`), avec la recette `InterProcessMutex` d'Apache Curator.

- Un philosophe prend **d'abord le verrou de la fourchette de plus petit numéro**, puis l'autre. Cet ordre global casse l'attente circulaire (le philosophe 5 prend 1 avant 5).
- ZooKeeper crée des nœuds **séquentiels** : les demandeurs sont servis dans l'ordre d'arrivée (équité).
- Les nœuds sont **éphémères** : si un philosophe tombe, sa session expire et ses verrous sont libérés automatiquement. C'est la limite n°1 de notre protocole, réglée.

| | Notre protocole à jetons | ZooKeeper |
|---|---|---|
| Composant central | aucun | un ensemble ZooKeeper (répliqué, 3 ou 5 serveurs) |
| Panne d'un philosophe | jeton perdu | verrou libéré automatiquement |
| Complexité du code | élevée (horloges, files, retransmissions) | faible (quelques lignes Curator) |
| Ce qu'on démontre | on comprend l'exclusion mutuelle distribuée | on sait utiliser un outil éprouvé |

## 12. Questions probables en soutenance

**Pourquoi ne pas garder `synchronized` ?**
Un verrou Java n'existe que dans une JVM. Nos philosophes sont des processus séparés, sans mémoire commune.

**Pourquoi l'horloge de la partie 1 ne suffit pas ?**
Elle est locale : les horloges de deux philosophes ne sont pas comparables. Lamport ajoute la règle `max(clock, ts) + 1` à la réception, ce qui rend les horodatages cohérents avec la causalité et permet de **classer toutes les demandes dans le même ordre partout**.

**Deux demandes ont le même `ts` : que se passe-t-il ?**
On départage avec l'identifiant du philosophe. L'ordre est total et identique pour tout le monde.

**Qu'est-ce qui garantit qu'une fourchette n'est jamais utilisée par deux philosophes ?**
L'unicité du jeton : on mange seulement avec ses deux jetons, et un jeton n'est qu'à un seul endroit.

**Quelle condition de Coffman est cassée ?**
L'attente circulaire, grâce à l'ordre total des demandes. En plus, on autorise une forme de « réquisition » : un philosophe qui attend rend son jeton à une demande plus prioritaire.

**Votre protocole est-il prouvé correct ?**
Nous avons un raisonnement (sections 7 et 8), pas une preuve formelle. Les tests ne peuvent montrer que l'absence de bug **dans les scénarios testés**. Une vérification formelle (model checking, par exemple TLA+) serait nécessaire pour toutes les exécutions possibles.
