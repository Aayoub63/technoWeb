# Don & Vous — plateforme de dons d'objets

TP Web serveur (M2) — Spring Boot. Application autonome : serveur web et base embarqués,
PostgreSQL possible en production. Une interface HTML rendue côté serveur (Thymeleaf) et une
API hypermédia (HAL) sont servies **sur les mêmes URL**, par négociation de contenu.

Membres du binôme : *à compléter*.

## Prérequis

- **JDK 21 ou plus récent** (testé avec le JDK 25). Les scripts le trouvent seuls, sinon définir `JAVA_HOME`.
- **Accès Internet au premier lancement** : le wrapper Maven télécharge Maven et les dépendances.
- **Docker** seulement pour la base PostgreSQL locale et les tests sur PostgreSQL (facultatifs).

## Lancer l'application

### Démonstration (profil `dev`)

```bash
./lancer.sh
```

Puis ouvrir <http://localhost:8080>. La base H2 est en mémoire : elle repart des données de
démonstration à chaque lancement. Comptes de démonstration (fictifs, profil `dev` uniquement) :

| Compte | Email | Mot de passe |
|---|---|---|
| Membre | `alice@exemple.test` (aussi `bruno@…`, `chloe@…`) | `demo-donetvous` |
| Administrateur | `admin@donetvous.test` | `admin-demo-2026` |

Les comptes de démonstration ont un genre déclaré différent, pour montrer les trois avatars du bandeau :
Alice (féminin), Bruno (masculin), Chloé (non précisé, avatar neutre).

### Avec PostgreSQL (profil `prod`)

`compose.yaml` démarre un PostgreSQL 17 local ; ses identifiants ne servent qu'à cet essai.

```bash
docker compose up -d --wait
DB_URL=jdbc:postgresql://localhost:5432/donetvous DB_USER=donetvous DB_PASSWORD=donetvous-local \
ADMIN_EMAIL=admin@exemple.test ADMIN_MOT_DE_PASSE='une longue phrase secrète' ./lancer.sh prod
```

Flyway crée le schéma au premier démarrage. Le compte administrateur est créé s'il n'existe pas
encore ; les lancements suivants n'ont plus besoin de `ADMIN_EMAIL` ni de `ADMIN_MOT_DE_PASSE`.
`docker compose down` arrête la base en gardant ses données (`down -v` les efface).

| Variable | Rôle |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | connexion à PostgreSQL (obligatoires en `prod`) |
| `ADMIN_EMAIL`, `ADMIN_MOT_DE_PASSE` | premier administrateur (facultatives) |
| `PROXIES_DE_CONFIANCE` | adresses des reverse proxies autorisés à poser `X-Forwarded-*` |
| `PORT` | port HTTP (8080 par défaut) |

En production, le cookie de session est `Secure` : l'application doit être servie en HTTPS,
derrière un reverse proxy. Les navigateurs acceptent ce cookie sur `http://localhost` pour un essai.

## Lancer les tests

```bash
./tester.sh            # 142 tests sur H2, sans Docker
./tester.sh postgres   # + 24 tests sur un vrai PostgreSQL 17 (Testcontainers)
```

## Utiliser l'API (client en ligne de commande)

L'authentification est la même pour tous les clients (session) ; toute requête qui modifie des
données doit porter le jeton CSRF, à relire après la connexion.

```bash
B=http://localhost:8080; C=cookies.txt
jeton() { curl -s -c $C -b $C $B/csrf | sed -E 's/.*"token":"([^"]+)".*/\1/'; }

curl -s $B/                                   # racine hypermédia : liens vers le reste
curl -s -c $C -b $C -H "X-CSRF-TOKEN: $(jeton)" \
     -d 'email=alice@exemple.test&motDePasse=demo-donetvous' $B/connexion   # 204
curl -s -b $C "$B/annonces?departement=63&motCle=velo"                     # HAL paginé
curl -s -b $C -D - -o /dev/null $B/annonces/1 | grep -i etag               # ETag
curl -s -b $C -X PUT -H "X-CSRF-TOKEN: $(jeton)" -H 'If-Match: "0…"' \
     -H 'Content-Type: application/json' -d @annonce.json $B/annonces/1     # 200, 412 ou 428
```

## Organisation du code

Monolithe modulaire, un paquet par fonctionnalité, chacun découpé en `domaine` /
`application` / `web` :

| Module | Rôle |
|---|---|
| `commun` | sécurité (dont la limitation des tentatives de connexion), erreurs (problem+json), ETag et cache HTTP, configuration web |
| `compte` | inscription, connexion, profils, suspension (sessions fermées) |
| `annonce` | annonces, catégories, recherche (Specification), événement `AnnoncePubliee` |
| `lot` | lots, dissolution avec instantané, statut recopié sur les annonces |
| `favori` | favoris (opérations idempotentes) |
| `recherche` | recherches sauvegardées et notifications (écouteur synchrone) |
| `messagerie` | conversations sur une annonce ou un lot |
| `reservation` | réservation pour un bénéficiaire qui a pris contact, page « Mes réservations » |
| `administration` | modération (masquage, suspension) et journal |
| `accueil` | page d'accueil (présentation, catégories, derniers dons, activité du membre) |

Les règles d'architecture (pas de cycle entre modules, pas de repository dans les contrôleurs,
journal en ajout seul…) sont vérifiées par `ArchitectureTest`.

Interface : Thymeleaf, une feuille de style et un petit script, sans framework. Illustrations SVG et police
Plus Jakarta Sans servies localement (`static/img`, `static/fonts`, licence SIL OFL).

Le rapport (architecture, modèle de données, démarche, ressources, URL et méthodes) est dans
`docs/rapport.pdf`.
