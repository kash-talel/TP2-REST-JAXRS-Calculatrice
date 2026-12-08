# TP2 REST : service web « Calculatrice » avec JAX-RS et Tomcat

**Matière :** Architecture MicroServices, MPSRCC1, FSS, 2026-2027
**Étudiant :** Mahdi Ghozzi

## Environnement

| Outil | Version |
|---|---|
| JDK | 17 (Eclipse Temurin 17.0.21) |
| Maven | 3.9.16 |
| Apache Tomcat | 10.1.62 (Jakarta EE 10, paquetages `jakarta.*`) |
| JAX-RS / Jersey | API 3.1.0 / Jersey 3.1.9 |
| Client de test | curl (`curl -i`), navigateur (Edge) |

## Contenu du dépôt

```
TP2/
├── RestWebApp/                     projet Maven (packaging war)
│   ├── pom.xml
│   └── src/main/java/com/exemple/rest/
│       ├── Calculatrice.java       logique métier
│       ├── RestApplication.java    activation de JAX-RS (@ApplicationPath("/api"))
│       ├── CalculRest.java         ressource /calcul
│       ├── Resultat.java           objet renvoyé en JSON
│       ├── Operation.java          objet de l'historique
│       └── OperationRest.java      ressource /operations (POST, GET, PUT, DELETE)
├── captures/                       captures de chaque requête (statut + en-têtes + corps)
├── tests.sh                        tous les tests curl du TP, dans l'ordre
└── resultats-tests.txt             sortie complète de tests.sh (statuts, en-têtes, corps)
```

## Construire, déployer, tester

```bash
cd RestWebApp
mvn clean package                                    # -> target/RestWebApp.war
cp target/RestWebApp.war $TOMCAT_HOME/webapps/       # déploiement
$TOMCAT_HOME/bin/startup.sh                          # (startup.bat sous Windows)
cd .. && bash tests.sh                               # rejoue tous les tests
```

> Remarque : le `pom.xml` de l'énoncé ne déclare pas de `web.xml`. Hors d'IntelliJ, `maven-war-plugin` 3.4.0 refusait alors de construire le war (`webxml attribute is required`). J'ai ajouté `<failOnMissingWebXml>false</failOnMissingWebXml>` dans la configuration du plugin. C'est bien l'annotation `@ApplicationPath` qui remplace le `web.xml`.

URL de base : `http://localhost:8080/RestWebApp/api`

| Partie de l'URL | Origine |
|---|---|
| `localhost:8080` | machine locale, port par défaut de Tomcat |
| `/RestWebApp` | nom du war (`<finalName>` du pom.xml) |
| `/api` | `@ApplicationPath("/api")` |
| `/calcul` | `@Path("/calcul")` sur la classe |
| `/somme` | `@Path("/somme")` sur la méthode |
| `?a=2&b=3` | paramètres lus par `@QueryParam` |

---

## Partie A : conception

**A.1. Pourquoi les calculs directs utilisent GET et non POST ?**
Un calcul direct **lit** un résultat sans rien créer ni modifier sur le serveur. GET est le verbe de lecture : il est *sûr* (sans effet de bord) et *idempotent*. Le navigateur, les proxys et les caches peuvent donc rejouer ou mettre en cache la requête sans risque. POST signifierait « créer quelque chose ».

**A.2. Comment s'appelle la partie après le `?` ?**
C'est la **chaîne de requête** (*query string*). Elle contient les **paramètres de requête** `a=2` et `b=3`, séparés par `&`.

**A.3. Différence entre `/operations` et `/operations/3` ?**
`/operations` désigne la **collection** de toutes les opérations. `/operations/3` désigne **un élément** précis de cette collection : l'opération d'identifiant 3.

**A.4. Statut si `/operations/99` n'existe pas ?**
**404 Not Found** : la ressource demandée n'existe pas.

## Partie C : premier service

Test (`resultats-tests.txt`) :
```
$ curl -i 'http://localhost:8080/RestWebApp/api/calcul/somme?a=2&b=3'
HTTP/1.1 200
Content-Type: text/plain

5
```

![Navigateur : somme](captures/00-c-7-navigateur-somme.png)

![curl : somme](captures/01-c-7-premier-service-200.png)

**Question C.1. Code obtenu avec POST à la place de GET ?**
```
HTTP/1.1 405
Allow: GET,OPTIONS
```
**405 Method Not Allowed**. L'URI `/calcul/somme` existe, mais aucune méthode de `CalculRest` n'est annotée `@POST` pour ce chemin. Jersey trouve la ressource, mais pas le verbe. Il répond 405 et indique dans l'en-tête `Allow` les verbes acceptés (GET, et OPTIONS que JAX-RS ajoute automatiquement).

![POST sur /calcul/somme : 405](captures/02-question-c-1-post-sur-une-methode-get-405.png)

## Partie D : compléter la calculatrice

| Requête | Statut | Corps |
|---|---|---|
| `GET /calcul/soustraction?a=10&b=4` | 200 | `6` |
| `GET /calcul/produit?a=6&b=7` | 200 | `42` |
| `GET /calcul/division?a=7&b=2` | 200 | `3.5` |
| `GET /calcul/division?a=7&b=0` | **400** | `Erreur : division par 0 impossible` |
| `GET /calcul/somme?a=2` | 200 | `2` |
| `GET /calcul/somme?a=abc&b=3` | **404** | page d'erreur HTML de Tomcat |
| `GET /calcul/produit/6/7` | 200 | `42` |

<details>
<summary><b>📸 Captures de la partie D (7 requêtes)</b></summary>

![soustraction](captures/03-d-1-soustraction-et-produit-200.png)

![produit](captures/04-d-1-soustraction-et-produit-200.png)

![division 7/2](captures/05-d-2-division-200.png)

![division par 0 : 400](captures/06-d-2-division-400.png)

![paramètre b absent](captures/07-d-3-observations-200.png)

![a=abc : 404](captures/08-d-3-observations-404.png)

![@PathParam produit/6/7](captures/09-d-4-pathparam-200.png)

</details>

**Question D.1. Valeur donnée à un paramètre entier absent ?**
JAX-RS donne la **valeur par défaut du type Java** : `0` pour un `int`. `somme?a=2` calcule donc `2 + 0 = 2`, sans erreur. Pour imposer une autre valeur, on peut utiliser `@DefaultValue`. Pour détecter l'absence, on peut utiliser le type `Integer` : il vaut alors `null`.

**Question D.2. Statut quand le paramètre n'est pas un entier ? La méthode a-t-elle été exécutée ?**
**404 Not Found**. La spécification JAX-RS impose ce code quand la conversion d'un `@QueryParam` (ou `@PathParam`) échoue. `"abc"` n'est pas convertible en `int`. La méthode `somme` **n'a pas été exécutée** : l'erreur est levée par Jersey pendant l'extraction des paramètres, avant l'appel. On le voit au corps : c'est la page d'erreur générique de Tomcat, pas une réponse de notre code. Un 400 serait sémantiquement plus juste, mais il faudrait le coder nous-mêmes.

**Question D.3. `@QueryParam` ou `@PathParam` ?**
`@QueryParam` lit une valeur dans la chaîne de requête (`?a=6&b=7`). Elle sert surtout pour les paramètres optionnels, les filtres ou les options. `@PathParam` lit un segment du chemin déclaré par un gabarit `{a}` dans `@Path`. Il sert à **identifier** une ressource. Pour `/operations/{id}`, on utilise **`@PathParam("id")`**.

## Partie E : JSON

```
$ curl -i 'http://localhost:8080/RestWebApp/api/calcul/somme/detail?a=2&b=3'
HTTP/1.1 200
Content-Type: application/json

{"a":2,"b":3,"operation":"somme","resultat":5.0}
```

**Question E.1. Qui a fabriqué le JSON ? D'où viennent les noms ?**
C'est **Jersey**, grâce à la dépendance `jersey-media-json-binding`, qui s'appuie sur **JSON-B** (implémentation Eclipse Yasson). La méthode renvoie un objet `Resultat` et annonce `application/json`. Jersey choisit alors un `MessageBodyWriter` capable de produire ce type et sérialise l'objet. Les noms `a`, `b`, `operation` et `resultat` viennent des **getters** de `Resultat` (`getA()` → `a`, `getOperation()` → `operation`…). JSON-B les trie par ordre alphabétique, d'où l'ordre du texte obtenu.

![Navigateur : JSON](captures/00-e-2-navigateur-json.png)

![curl : somme/detail](captures/10-e-2-json-200.png)

**E.3. En-tête Accept**

| Requête | Statut |
|---|---|
| `Accept: application/json` | 200 |
| `Accept: application/xml` | **406 Not Acceptable** |

**Question E.2. Pourquoi la seconde est refusée ?**
Avec `Accept`, le client annonce qu'il n'accepte **que** du XML. La méthode déclare `@Produces(MediaType.APPLICATION_JSON)` : elle ne sait produire que du JSON. Jersey fait la négociation de contenu avant d'appeler la méthode. Il ne trouve aucune représentation compatible et répond 406.

![Accept JSON : 200](captures/11-e-3-en-tete-accept-200.png)

![Accept XML : 406](captures/12-e-3-en-tete-accept-406.png)

**E.4. Exercice `divisionDetail`**

| Requête | Statut | Corps |
|---|---|---|
| `GET /calcul/division/detail?a=7&b=2` | 200 | `{"a":7,"b":2,"operation":"division","resultat":3.5}` |
| `GET /calcul/division/detail?a=7&b=0` | 400 | `{"erreur":"Erreur : division par 0 impossible"}` |

<details>
<summary><b>📸 Captures E.4</b></summary>

![divisionDetail 200](captures/13-e-4-divisiondetail-200.png)

![divisionDetail 400](captures/14-e-4-divisiondetail-400.png)

</details>

En cas d'erreur, j'ai choisi de renvoyer aussi un corps **JSON**, cohérent avec le `@Produces` de la méthode, plutôt que du texte brut.

## Partie F : ressource `operations`

### F.3 : série de tests (création et lecture)

| N° | Requête | Corps envoyé | Statut obtenu | Réponse obtenue |
|---|---|---|---|---|
| 1 | `POST /operations` | `{"operateur":"somme","a":8,"b":2}` | **201** | `{"a":8,"b":2,"id":1,"operateur":"somme","resultat":10.0}`, `Location: …/api/operations/1` |
| 2 | `POST /operations` | `{"operateur":"division","a":7,"b":2}` | **201** | `{"a":7,"b":2,"id":2,"operateur":"division","resultat":3.5}`, `Location: …/operations/2` |
| 3 | `GET /operations` | — | **200** | `[{…"id":1…},{…"id":2…}]` (les deux opérations) |
| 4 | `GET /operations/2` | — | **200** | `{"a":7,"b":2,"id":2,"operateur":"division","resultat":3.5}` |
| 5 | `GET /operations/99` | — | **404** | pas de corps renvoyé par le service (Tomcat ajoute sa page d'erreur HTML) |
| 6 | `POST /operations` | `{"operateur":"division","a":7,"b":0}` | **400** | `{"erreur":"Calcul impossible"}` |
| 7 | `POST /operations` | `{"operateur":"racine","a":9,"b":0}` | **400** | `{"erreur":"Calcul impossible"}` |

<details>
<summary><b>📸 Captures des tests 1 à 7</b></summary>

![Test 1](captures/15-f-3-creation-et-lecture-tests-1-a-7-201.png)

![Test 2](captures/16-f-3-creation-et-lecture-tests-1-a-7-201.png)

![Test 3](captures/17-f-3-creation-et-lecture-tests-1-a-7-200.png)

![Test 4](captures/18-f-3-creation-et-lecture-tests-1-a-7-200.png)

![Test 5](captures/19-f-3-creation-et-lecture-tests-1-a-7-404.png)

![Test 6](captures/20-f-3-creation-et-lecture-tests-1-a-7-400.png)

![Test 7](captures/21-f-3-creation-et-lecture-tests-1-a-7-400.png)

</details>

### F.4 : PUT (fait seul)

```java
@PUT
@Path("/{id}")
@Consumes(MediaType.APPLICATION_JSON)
public Response modifier(@PathParam("id") int id, Operation op) {
    if (!OPERATIONS.containsKey(id)) return Response.status(Response.Status.NOT_FOUND).build();
    if (!calculer(op)) return Response.status(Response.Status.BAD_REQUEST).entity(ERREUR_CALCUL).build();
    op.setId(id);
    OPERATIONS.put(id, op);
    return Response.ok(op).build();
}
```

L'existence est vérifiée **avant** le calcul. Ainsi, un PUT sur un identifiant inconnu donne toujours 404, même si le corps est invalide.

| Requête | Corps | Statut | Réponse |
|---|---|---|---|
| `PUT /operations/1` | `{"operateur":"produit","a":8,"b":2}` | 200 | `{"a":8,"b":2,"id":1,"operateur":"produit","resultat":16.0}` |
| `GET /operations/1` | — | 200 | `{"a":8,"b":2,"id":1,"operateur":"produit","resultat":16.0}` |
| `PUT /operations/99` | `{"operateur":"produit","a":8,"b":2}` | 404 | vide |
| `PUT /operations/1` | `{"operateur":"division","a":8,"b":0}` | 400 | `{"erreur":"Calcul impossible"}` |

<details>
<summary><b>📸 Captures F.4 (PUT)</b></summary>

![PUT 200](captures/22-f-4-put-200.png)

![GET après PUT](captures/23-f-4-put-200.png)

![PUT 404](captures/24-f-4-put-404.png)

![PUT 400](captures/25-f-4-put-400.png)

</details>

### F.5 : DELETE (fait seul)

```java
@DELETE
@Path("/{id}")
public Response supprimer(@PathParam("id") int id) {
    if (OPERATIONS.remove(id) == null) return Response.status(Response.Status.NOT_FOUND).build();
    return Response.noContent().build();
}
```

| Requête | Statut obtenu |
|---|---|
| `DELETE /operations/1` | **204** |
| `GET /operations/1` | **404** |
| `DELETE /operations/1` | **404** |

<details>
<summary><b>📸 Captures F.5 (DELETE)</b></summary>

![DELETE 204](captures/26-f-5-delete-204.png)

![GET après DELETE 404](captures/27-f-5-delete-404.png)

![second DELETE 404](captures/28-f-5-delete-404.png)

</details>

La sortie brute de chaque requête (`curl -i`) est dans [`resultats-tests.txt`](resultats-tests.txt).

---

## Questions de synthèse

### 1. Tableau A.1 avec les codes de statut

| Verbe | URI | Rôle | Statuts possibles |
|---|---|---|---|
| GET | `/calcul/somme?a=&b=` | a + b | 200 ; 404 si paramètre non entier ; 405 si autre verbe |
| GET | `/calcul/soustraction?a=&b=` | a − b | 200 ; 404 ; 405 |
| GET | `/calcul/produit?a=&b=` | a × b | 200 ; 404 ; 405 |
| GET | `/calcul/division?a=&b=` | a ÷ b | 200 ; **400** si b = 0 ; 404 ; 405 |
| POST | `/operations` | crée une opération | **201** + `Location` ; 400 (calcul impossible) ; 415 si le corps n'est pas du JSON |
| GET | `/operations` | toutes les opérations | 200 (tableau éventuellement vide) |
| GET | `/operations/{id}` | une opération | 200 ; **404** |
| PUT | `/operations/{id}` | modifie une opération | 200 ; 400 ; 404 ; 415 |
| DELETE | `/operations/{id}` | supprime une opération | **204** ; 404 |

Une négociation impossible (`Accept` incompatible) donne 406 sur toutes les lignes.

### 2. Annotations JAX-RS utilisées

| Annotation | Rôle |
|---|---|
| `@ApplicationPath("/api")` | active JAX-RS et fixe le préfixe commun de toutes les URI. |
| `@Path` | associe une classe ou une méthode à un chemin d'URI, éventuellement avec gabarit `{id}`. |
| `@GET`, `@POST`, `@PUT`, `@DELETE` | indiquent à quel verbe HTTP répond la méthode. |
| `@Produces` | déclare le type MIME de la réponse (`text/plain`, `application/json`) ; sert à la négociation avec `Accept`. |
| `@Consumes` | déclare le type MIME du corps accepté ; le JSON reçu est converti en objet Java. |
| `@QueryParam` | injecte la valeur d'un paramètre de la chaîne de requête, converti dans le type Java. |
| `@PathParam` | injecte la valeur d'un segment variable du chemin. |
| `@Context` | injecte un objet du contexte d'exécution (ici `UriInfo`, pour construire l'URI `Location`). |

### 3. JAX-RS ou Jersey ?

**JAX-RS** (Jakarta RESTful Web Services) est une **spécification** : un ensemble d'interfaces et d'annotations (`jakarta.ws.rs.*`) qui décrit comment écrire un service REST en Java. **Jersey** est une **implémentation** de cette spécification, l'implémentation de référence. Elle fournit le code qui lit les annotations, aiguille les requêtes, convertit les paramètres et produit le JSON. Notre code n'importe que `jakarta.ws.rs.*`. On pourrait remplacer Jersey par RESTEasy ou Apache CXF sans le modifier.

### 4. Rôle de Tomcat ; pourquoi un `.war` ?

Tomcat est un **conteneur de servlets**. Il écoute le port 8080, gère les connexions HTTP et les threads, puis transmet chaque requête à l'application déployée. Ici, c'est la servlet de Jersey (`jersey-container-servlet`) qui la reçoit. Notre projet n'a **pas** de méthode `main` ni de serveur intégré : c'est un composant qui a besoin d'un serveur hôte. Le format standard pour déployer une application web dans un conteneur Jakarta EE est le **WAR** (Web ARchive), avec ses classes et ses bibliothèques dans `WEB-INF/`. Un `.jar` exécutable embarquerait son propre serveur, comme le fera Spring Boot au TP3.

### 5. Stateless et liste des opérations

Le principe stateless concerne **l'état de la session du client** : le serveur ne doit pas se souvenir de « où en est » un client entre deux requêtes. Chaque requête doit contenir tout ce qu'il faut pour être traitée. Ici, aucune information de conversation n'est mémorisée : pas de session, pas de « dernier calcul de tel client ». Les opérations sont un **état des ressources**, partagé par tous les clients et adressable par URI. C'est exactement ce qu'une base de données contiendrait. N'importe quelle requête `GET /operations/2` donne le même résultat, quel que soit le client et ce qu'il a fait avant. Le principe est donc respecté.

### 6. Répéter POST et PUT

Vérifié en fin de `tests.sh` :
- **Deux POST identiques** `{"operateur":"somme","a":1,"b":1}` créent **deux** ressources distinctes (id 3 puis id 4, deux `Location` différents). POST n'est **pas idempotent** : chaque répétition a un nouvel effet.
- **Deux PUT identiques** sur `/operations/2` renvoient deux fois `200` avec le même contenu. Après la seconde requête, l'état est exactement le même qu'après la première. PUT est **idempotent** : il fixe l'état de la ressource, il n'en crée pas de nouvelle.

C'est pour cela qu'un client peut rejouer un PUT sans risque après une coupure réseau, mais pas un POST : il risquerait un doublon.

<details>
<summary><b>📸 Captures : idempotence POST / PUT</b></summary>

![POST #1](captures/29-synthese-q6-idempotence-201.png)

![POST #2](captures/30-synthese-q6-idempotence-201.png)

![PUT #1](captures/31-synthese-q6-idempotence-200.png)

![PUT #2](captures/32-synthese-q6-idempotence-200.png)

![état final](captures/33-synthese-q6-idempotence-200.png)

</details>
