# Don & Vous

Plateforme de dons d'objets entre particuliers, réalisée pour le TP Technologie Web (M2) avec Spring Boot.
L'application tourne seule, avec son serveur web et une base H2 embarqués ; en production, elle peut
utiliser PostgreSQL. Les mêmes URL servent l'interface HTML, rendue côté serveur par Thymeleaf, et
l'API hypermédia (HAL) : la négociation de contenu choisit la représentation.

Binôme : Ayoub Allili et Saad Belmouden.

## Prérequis

- un JDK 21 ou plus récent (testé avec le JDK 25). Les scripts le trouvent tout seuls, sinon il faut définir `JAVA_HOME` ;
- un accès à Internet au premier lancement, le temps que le wrapper Maven télécharge Maven et les dépendances ;
- Docker, uniquement pour la base PostgreSQL locale et les tests sur PostgreSQL, qui sont facultatifs.

## Lancer l'application

### Démonstration (profil `dev`)

```bash
./lancer.sh
```

Ouvrir ensuite <http://localhost:8080>. La base H2 vit en mémoire et repart des données de
démonstration à chaque lancement. Les comptes ci-dessous sont fictifs et n'existent qu'avec le profil `dev` :

| Compte | Email | Mot de passe |
|---|---|---|
| Membre | `alice@exemple.test` (aussi `bruno@…`, `chloe@…`) | `demo-donetvous` |
| Administrateur | `admin@donetvous.test` | `admin-demo-2026` |

Chaque compte de démonstration a déclaré un genre différent, ce qui montre les trois avatars du bandeau :
Alice (féminin), Bruno (masculin) et Chloé (non précisé, avatar neutre).

### Avec PostgreSQL (profil `prod`)

`compose.yaml` démarre un PostgreSQL 17 en local. Ses identifiants ne servent qu'à cet essai.

```bash
docker compose up -d --wait
DB_URL=jdbc:postgresql://localhost:5432/donetvous DB_USER=donetvous DB_PASSWORD=donetvous-local \
ADMIN_EMAIL=admin@exemple.test ADMIN_MOT_DE_PASSE='une longue phrase secrète' ./lancer.sh prod
```

Au premier démarrage, Flyway crée le schéma et l'application crée le compte administrateur s'il
n'existe pas encore. Les lancements suivants n'ont plus besoin de `ADMIN_EMAIL` ni de
`ADMIN_MOT_DE_PASSE`. `docker compose down` arrête la base et garde ses données ; `down -v` les efface.

| Variable | Rôle |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | connexion à PostgreSQL (obligatoires en `prod`) |
| `ADMIN_EMAIL`, `ADMIN_MOT_DE_PASSE` | premier administrateur (facultatives) |
| `PROXIES_DE_CONFIANCE` | adresses des reverse proxies autorisés à poser `X-Forwarded-*` |
| `PORT` | port HTTP (8080 par défaut) |

En production, le cookie de session porte l'attribut `Secure` : il faut servir l'application en HTTPS,
derrière un reverse proxy. Pour un essai, Chrome et Firefox acceptent quand même ce cookie sur `http://localhost`.

## Lancer les tests

```bash
./tester.sh            # 147 tests sur H2, sans Docker
./tester.sh postgres   # + 24 tests sur un vrai PostgreSQL 17 (Testcontainers)
```

## Utiliser l'API (client en ligne de commande)

Tous les clients s'authentifient de la même façon, par session. Une requête qui modifie des données
doit porter le jeton CSRF, qu'il faut relire après la connexion.

```bash
B=http://localhost:8080; C=cookies.txt
jeton() { curl -s -c $C -b $C $B/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/'; }

curl -s $B/                                   # racine hypermédia : liens vers le reste
curl -s -c $C -b $C -H "X-CSRF-TOKEN: $(jeton)" \
     -d 'email=alice@exemple.test&motDePasse=demo-donetvous' $B/connexion   # 204
curl -s -b $C "$B/annonces?departement=63&motCle=velo"                     # HAL paginé
E=$(curl -s -b $C -o annonce.json -D - $B/annonces/1 | grep -i '^etag:' | cut -d' ' -f2 | tr -d '\r')
curl -s -b $C -X PUT -H "X-CSRF-TOKEN: $(jeton)" -H "If-Match: $E" \
     -H 'Content-Type: application/json' -d @annonce.json $B/annonces/1     # 200
```

La lecture enregistre l'annonce dans `annonce.json` et son ETag dans `E`. Le PUT renvoie la même
représentation : il répond 200, puis 412 si on le rejoue avec l'ancien ETag, et 428 sans `If-Match`.

## Organisation du code

Le code forme un monolithe modulaire : un paquet par fonctionnalité, découpé en `domaine`,
`application` et `web`.

| Module | Rôle |
|---|---|
| `commun` | sécurité (dont la limitation des connexions et des inscriptions), erreurs (problem+json), ETag et cache HTTP, configuration web |
| `compte` | inscription, connexion, profils, suspension (sessions fermées) |
| `annonce` | annonces, catégories, recherche (Specification), événement `AnnoncePubliee` |
| `lot` | lots, dissolution avec instantané, statut recopié sur les annonces |
| `favori` | favoris (opérations idempotentes) |
| `recherche` | recherches sauvegardées et notifications (écouteur synchrone) |
| `messagerie` | conversations sur une annonce ou un lot |
| `reservation` | réservation pour un bénéficiaire qui a pris contact, page « Mes réservations » |
| `administration` | modération (masquage, suspension) et journal |
| `accueil` | page d'accueil (présentation, catégories, derniers dons, activité du membre) |

`ArchitectureTest` vérifie les règles d'architecture : pas de cycle entre modules, pas de repository
dans les contrôleurs, un journal en ajout seul, entre autres.

L'interface se limite à des gabarits Thymeleaf, une feuille de style et un petit script, sans framework.
Sa mise en page reprend celle des petites annonces de la presse locale. L'application sert elle-même les
illustrations SVG et les polices Archivo et Source Sans 3, sous licence SIL OFL (`static/img`, `static/fonts`).

Le rapport (architecture, modèle de données, démarche, ressources, URL et méthodes) est remis en
PDF dans l'archive ZIP, à côté de ce dépôt.
