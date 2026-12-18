# Don & Vous — Rapport du TP Web serveur

**Membres du binôme :** *Nom Prénom 1* — *Nom Prénom 2* (à compléter)

**Formation :** Master 2 informatique — TP Web serveur (Yannick Loiseau)

## 1. Le projet en bref

Don & Vous est une plateforme de dons d'objets entre particuliers. Un membre publie des annonces (titre, description, état, date de publication, zone géographique, mode de remise, mots-clés), regroupe éventuellement plusieurs objets dans un lot, et met au point le don avec les personnes intéressées par une messagerie interne. Les visiteurs recherchent et filtrent les annonces ; les membres gèrent des favoris et des recherches sauvegardées qui les notifient des nouvelles annonces correspondantes. Un rôle d'administration modère les annonces et les comptes.

L'application est autonome (Spring Boot, Tomcat embarqué) et sert **deux représentations sur les mêmes URL** : des pages HTML rendues côté serveur (Thymeleaf) pour les navigateurs et du HAL+JSON (Spring HATEOAS) pour tout autre client (SPA, application mobile, ligne de commande). Le choix se fait par l'en-tête `Accept`.

## 2. Architecture

### 2.1 Vue d'ensemble

Un **monolithe modulaire** : un paquet Java par fonctionnalité, chacun découpé en trois couches.

- `domaine` : entités JPA, énumérations, objets de valeur, interfaces de repository Spring Data. Les règles métier vivent dans les méthodes des entités (`Annonce.reserverPour`, `Lot.dissoudre`…), jamais dans des setters.
- `application` : services transactionnels (cas d'utilisation) et classes de permissions.
- `web` : contrôleurs (un contrôleur HTML et un contrôleur API par ressource), représentations, assembleurs de liens HAL.

```
        navigateur (Accept: text/html)        client API (Accept: application/hal+json)
                         \                              /
                     reverse proxy (X-Forwarded-*)  →  instances Spring Boot (1..n)
                                       |
             PageController   ApiController     ← même URL, choix par Accept
                         \     /
                     Service applicatif   ← autorisation, transaction, règles
                           |
               Entités + repositories     ← invariants, Specification
                           |
       H2 (dev) / PostgreSQL (prod)  +  sessions Spring Session JDBC
```

| Module | Responsabilité | Dépend de |
|---|---|---|
| commun | sécurité, erreurs (problem+json), ETag, cache, configuration web | — |
| compte | inscription, connexion, profils, suspension | commun |
| annonce | annonces, catégories, recherche, événement AnnoncePubliee | compte |
| lot | lots, dissolution, statut recopié sur les annonces | annonce, compte |
| favori | favoris | annonce, compte |
| recherche | recherches sauvegardées, notifications | annonce, compte |
| messagerie | conversations et messages | annonce, lot, compte |
| reservation | réservation d'une annonce ou d'un lot, page « Mes réservations » | annonce, lot, messagerie |
| administration | modération et journal | annonce, compte |
| accueil | page d'accueil HTML (présentation, catégories, derniers dons, activité du membre) | annonce, favori, recherche, messagerie |

Il n'y a **aucun cycle** entre modules : par exemple, le module `annonce` ne connaît ni les lots ni les notifications. Il publie un événement que le module `recherche` écoute (Observer), et une annonce ne garde du lot que son identifiant. Ces règles sont vérifiées à chaque build par des tests ArchUnit.

### 2.2 Choix techniques

| Élément | Choix | Raison |
|---|---|---|
| Langage, cadre | Java 21 (cible), Spring Boot 4.1.2 | LTS, compatibilité vérifiée (Boot 4.1 : Java 17 à 27) |
| Persistance | Spring Data JPA, Hibernate 7.4, Flyway | schéma versionné, identique en dev et en prod |
| Base | H2 (mode PostgreSQL) en dev, PostgreSQL en prod | profils `dev` et `prod` |
| Web | Spring MVC, Thymeleaf, Spring HATEOAS (HAL) | HTML côté serveur et hypermédia |
| Sécurité | Spring Security 7, sessions Spring Session JDBC | sessions partagées entre instances |
| Tests | JUnit 6, Mockito, MockMvc, Testcontainers, ArchUnit | trois niveaux de tests et règles d'architecture |

### 2.3 Passage à l'échelle et reverse proxy

- **Sans état en mémoire** : les sessions (et donc le jeton CSRF) sont stockées en base par Spring Session JDBC. N'importe quelle instance peut traiter n'importe quelle requête, sans affinité de session au répartiteur. Une sonde `/actuator/health` est exposée pour le répartiteur.
- **Reverse proxy** : `server.forward-headers-strategy=native` (valve Tomcat). Seuls les proxys de confiance (`server.tomcat.remoteip.internal-proxies`) peuvent poser `X-Forwarded-*`, sinon un client pourrait falsifier l'hôte des liens HAL.
- **Cache partagé** : les pages et ressources publiques consultées sans session sont en `public, max-age`, donc un cache de reverse proxy peut les servir sans solliciter l'application (voir § 5).
- **Fichiers statiques** versionnés par empreinte de contenu, servis avec `max-age=1 an, immutable`.
- **Limitation des connexions** : les compteurs d'échecs sont en base eux aussi, donc communs à toutes les instances (voir § 5).

### 2.4 Interface

Pages rendues côté serveur, sans framework JavaScript : une seule feuille de style, un petit script d'amélioration progressive (menu repliable, menu du compte, état du bouton de favori, défilement des conversations) et des pages qui fonctionnent sans lui. Les illustrations (accueil, catégories, avatars, états vides) sont des fichiers SVG locaux ; la police Plus Jakarta Sans est servie par l'application (licence SIL OFL, `static/fonts/OFL.txt`), ce qui respecte la CSP `default-src 'self'`. Le bandeau d'un membre affiche son nom et un avatar choisi d'après le genre qu'il a déclaré, neutre s'il n'en a pas déclaré ; ce genre n'apparaît nulle part ailleurs.

## 3. Modèle de données

| Table | Contenu | Contraintes principales |
|---|---|---|
| utilisateur | email, nom affiché, hash du mot de passe (BCrypt), rôle, statut, genre (facultatif), version | email unique ; rôle MEMBRE ou ADMIN ; statut ACTIF ou SUSPENDU ; genre FEMME, HOMME ou absent |
| departement | référentiel des 101 départements (zone géographique) | clé primaire = code |
| annonce | titre, description, catégorie, état, disponibilité, visibilité, département, ville, mode de remise, dates, auteur, lot, bénéficiaire, version | voir ci-dessous |
| annonce_mot_cle | mots-clés normalisés (minuscules, sans accents) | clé (annonce, mot-clé), index sur le mot-clé |
| lot | titre, donneur, statut, bénéficiaire, version | unique (id, donneur) ; cohérence statut/bénéficiaire |
| lot_composition_dissoute | instantané d'un lot au moment de sa dissolution | clé (lot, annonce) |
| favori | membre, annonce, date | unique (membre, annonce) |
| recherche_sauvegardee (+ recherche_mot_cle) | critères (catégorie comprise), alertes actives | — |
| notification | recherche, annonce, lue | unique (recherche, annonce) |
| conversation | annonce **ou** lot, donneur, demandeur, dates de lecture | voir ci-dessous |
| message | conversation, auteur, contenu, date | — |
| action_moderation | admin, action, cible, motif, date | journal en ajout seul |
| spring_session(_attributes) | sessions HTTP partagées | schéma fourni par Spring Session |
| tentative_connexion | échecs de connexion par clé (IP, compte, compte + IP) et début de fenêtre | clé primaire = clé ; purgée toutes les heures |

Quatre dimensions sont **séparées** : l'*état* physique de l'objet (NEUF… POUR_PIECES), la *disponibilité* de l'annonce (DISPONIBLE, RESERVEE, DONNEE, RETIREE), sa *visibilité* (décision de modération) et le *statut* du compte. Le retrait d'une annonce est **logique** : aucune donnée référencée n'est supprimée.

Les invariants importants sont protégés **dans la base** quand c'est possible. Les contraintes suivantes ont été exécutées sur H2 et sur PostgreSQL 17, et un test les vérifie sur les deux :

- une annonce ne rejoint qu'un lot **de son propre auteur** : clé étrangère composite `(lot_id, auteur_id) → lot(id, donneur_id)` ;
- une conversation porte sur **exactement un sujet** (`CHECK`) ; son donneur est **l'auteur du sujet** (clés étrangères composites) ; on ne converse pas avec soi-même ; une seule conversation par (sujet, demandeur) ;
- une annonce réservée hors lot a un bénéficiaire, différent de l'auteur ; une annonce de lot n'en a pas, car **le bénéficiaire d'un lot est porté par le lot seul**.

Les règles qui portent sur plusieurs lignes sont garanties par le code Java et des tests : au moins 2 annonces par lot, même statut pour toutes les annonces d'un lot, auteur d'un message participant à la conversation, pas de favori sur sa propre annonce.

## 4. Démarche

1. **Analyse du sujet** : exigences explicites, règles déduites, propositions et améliorations facultatives, séparées et tracées ; ambiguïtés tranchées et justifiées (zone = département, « envoi possible » inclut la main propre, notifications internes, etc.).
2. **Revues critiques de la conception** avant tout code. Elles ont corrigé plusieurs erreurs : une exemption CSRF dangereuse avec HTTP Basic, un ETag calculé à partir de `@Version` (incorrect pour une représentation), une dépendance circulaire entre annonces et lots, un GET qui modifiait l'état.
3. **Vérification plutôt que supposition** : versions vérifiées sur Maven Central ; comportements de Spring vérifiés dans le code source (filtre d'ETag, `checkNotModified`, CSRF différé et masqué, index des sessions JDBC) ; contraintes SQL exécutées sur H2 et sur PostgreSQL avant d'écrire le schéma.
4. **Développement vertical**, module par module : domaine, service, API, pages, tests. Le module Annonce, complet (HTML, HAL, ETag, If-Match, tests), a servi de modèle aux autres.
5. **Tests continus** : 142 tests sur H2 et 24 sur PostgreSQL, tous verts.
6. **Relecture critique** du code, puis correction des seuls défauts confirmés, chacun avec un test.
7. **Travail à deux** : une branche par membre et par sujet (`prenom/sujet`), intégrée dans `main` l'un après l'autre. Avant d'intégrer sa partie, chacun vérifie que celle de l'autre compile et passe les tests.


## 5. Mécanismes HTTP communs à toutes les ressources

**Négociation de contenu.** Chaque URL a un contrôleur HTML (`produces=text/html`) et un contrôleur API (`produces=application/hal+json, application/json`), qui appellent le même service. Un navigateur demande `text/html` explicitement ; sans préférence (`*/*` ou pas d'`Accept`), le serveur répond en HAL. Un type impossible donne **406**, un corps au mauvais format **415**. Les erreurs sont négociées aussi : `application/problem+json` (RFC 9457) ou une page HTML.

**Hypermédia.** La racine `GET /` décrit l'API (liens `annonces` templatisé, `lots`, `connexion`, `csrf`…). Chaque représentation porte ses liens de navigation, et **seulement les liens d'action que l'utilisateur courant a le droit d'utiliser** (`modifier`, `donner`, `retirer`, `reservation`, `contacter`, `favori`, `moderer`…). Ils sont calculés par les mêmes classes de permissions que celles qui autorisent les opérations.

**Relations d'action et méthodes.** HAL ne transporte pas la méthode : elle est fixée par la relation.

| Relation | Méthode et corps | Réponses |
|---|---|---|
| modifier | PUT, représentation complète (JSON), If-Match | 200, 412, 428 |
| donner | PATCH merge-patch `{"disponibilite":"DONNEE"}` (lot : `{"statut":"DONNE"}`), If-Match | 200, 409, 412, 428 |
| retirer / dissoudre | DELETE, If-Match | 204, 409, 412, 428 |
| reservation | GET ; PUT `{"beneficiaire": id}` ; DELETE | 200, 204, 404, 409 |
| contacter | POST `{"message": "…"}` | 201, 303, 409 |
| favori | PUT ; DELETE (idempotents) | 201, 204, 409 |
| composition (lot, templatisée) | PUT ou DELETE sur /lots/{id}/annonces/{annonceId} | 204, 409 |
| moderer | PATCH `{"visibilite": "MASQUEE", "motif": "…"}` | 200, 409, 422 |

**Formulaires HTML.** Les formulaires envoient PUT, PATCH et DELETE avec un champ caché `_method`. Chaque POST réussi répond par une redirection **303 See Other** (Post/Redirect/Get).

**Requêtes conditionnelles.**

- *Validation (GET)* : un ETag fort est posé sur les réponses GET, et `If-None-Match` donne **304**. Les pages et collections reçoivent l'empreinte de leur corps (`ShallowEtagHeaderFilter`). Les ressources modifiables de l'API reçoivent un ETag calculé par le même convertisseur HAL que la réponse : un test vérifie qu'il est égal à l'empreinte exacte des octets envoyés.
- *Concurrence optimiste (PUT, PATCH, DELETE de l'API)* : `If-Match` est **obligatoire** (**428** sinon) et comparé à la représentation actuelle (**412** si elle a changé). Le `@Version` JPA couvre ensuite l'intervalle jusqu'au commit (une modification concurrente donne aussi 412). Les formulaires HTML transmettent la version dans un champ caché (**409** en cas de conflit).
- `Last-Modified` n'est pas utilisé : un seul validateur, mais exact (`If-None-Match` est de toute façon prioritaire sur `If-Modified-Since`).

**En-têtes de cache.**

| Situation | Cache-Control |
|---|---|
| ressource publique, visiteur anonyme | `public, max-age=60` (30 pour les collections) |
| ressource publique, utilisateur connecté (API) | `private, no-cache` (revalidation par ETag) |
| page HTML d'un utilisateur connecté | `no-store` (contient un jeton CSRF masqué différemment à chaque requête) |
| données privées : /moi et ses listes, conversations, réservations, administration | `no-store` |

Toutes les réponses portent `Vary: Accept, Cookie`. Une page publique consultée sans session ne contient ni jeton CSRF ni donnée personnelle et ne crée pas de session : elle peut donc être partagée par un cache.

**Sécurité.** Il n'y a qu'un mécanisme d'authentification : la session, pour tous les clients. Le CSRF s'applique donc partout, sans exception. Un client API lit le jeton sur `GET /csrf` et le renvoie dans `X-CSRF-TOKEN` ; le jeton change à la connexion, avec l'identifiant de session. Sans session, un navigateur est redirigé vers `/connexion` ; un client API reçoit **401** avec problem+json.

Les droits sont vérifiés à trois niveaux : règles d'URL, `@PreAuthorize` sur le service d'administration, et contrôle de propriété dans chaque service. Ce dernier passe par des requêtes limitées au propriétaire, qui donnent **404** pour une ressource privée d'autrui et **403** pour une ressource publique sans le droit d'agir.

Mots de passe : BCrypt, de 12 caractères à 72 octets (au-delà, BCrypt ignorerait la fin du mot de passe). En-tête CSP stricte (aucun script en ligne). Suspendre un compte supprime ses sessions en base, sur toutes les instances.

**Limitation des tentatives de connexion.** Trois compteurs d'échecs, sur une fenêtre fixe de 15 minutes, sont tenus en base (donc communs à toutes les instances) : 5 échecs pour un compte depuis une même adresse IP, 30 pour une adresse IP tous comptes confondus, 50 pour un compte toutes adresses confondues. Au-delà, la tentative est refusée sans vérifier le mot de passe : **429** avec `Retry-After` pour l'API, retour au formulaire avec un message pour le navigateur. Le blocage cesse avec la fenêtre : il n'y a jamais de verrouillage définitif. Le compteur compte + IP laisse le titulaire se connecter depuis chez lui pendant qu'une autre adresse est bloquée ; une connexion réussie efface ce seul compteur, pas celui de l'adresse. L'incrément est une seule instruction SQL, sans perte en cas d'échecs simultanés (vérifié sur H2 et PostgreSQL).

Après la connexion, un visiteur revient à l'annonce ou au lot qu'il consultait (paramètre `retour`, limité à `/annonces/{id}` et `/lots/{id}` pour éviter toute redirection ouverte).

## 6. Ressources : URL, méthodes et représentations

Légende : **H** = text/html, **J** = application/hal+json (et application/json), **F** = formulaire HTML (`_method` pour PUT, PATCH, DELETE), **P** = corps JSON (merge-patch accepté pour PATCH).

### 6.1 Racine, compte et profils

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| / | GET | J (liens de l'API) ; H : page d'accueil (personnalisée pour un membre) | tous | 200 |
| /csrf | GET | JSON {headerName, token} | tous | 200, no-store |
| /inscription | GET, POST | H (formulaire), F ; J en POST | visiteur | 201 + Location, 303, 409 (email pris), 422 |
| /connexion | GET, POST | H ; POST formulaire pour tous | tous | 204 (API), 303 (HTML), 401, 429 (trop d'échecs) |
| /deconnexion | POST | — | connecté | 204 (API), 303 (HTML) |
| /moi | GET | H, J (liens vers tout l'espace du membre) | connecté | 200, no-store |
| /moi | PATCH {genre} | F, P (FEMME, HOMME ou null : avatar du bandeau) | connecté | 200, 303 |
| /moi/reservations | GET | H, J (réservations reçues et accordées) | membre | 200, no-store |
| /utilisateurs/{id} | GET | H, J (profil public, jamais l'email ni le genre) | tous | 200, 404 (compte suspendu ou administrateur) |

### 6.2 Annonces

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /annonces?q&departement&categorie&etat&modeRemise&motCle&auteur&disponibles&page&size&sort | GET | H (filtres), J (PagedModel : liens first/prev/next/last) | tous | 200, 400 (tri non autorisé) |
| /annonces | POST | F, P | membre | 201 + Location + ETag, 303, 401, 422 |
| /annonces/{id} | GET | H, J (liens selon les droits) | tous si visible | 200, 304, 404, 410 (retirée) |
| /annonces/{id} | PUT | F, P (remplacement) | auteur | 200 + ETag, 403, 409, 412, 428, 422 |
| /annonces/{id} | PATCH {disponibilite: DONNEE} | F, P | auteur | 200, 409 (annonce de lot), 412, 428 |
| /annonces/{id} | DELETE (retrait logique) | F, J | auteur | 204, 303, 409, 412, 428 |
| /annonces/nouvelle, /annonces/{id}/modifier | GET | H (formulaires) | membre, auteur | 200 |
| /moi/annonces | GET | H, J (toutes, y compris retirées ou masquées) | membre | 200, privé |

### 6.3 Lots

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /lots | GET | H, J (lots en cours et visibles) | tous | 200 |
| /lots | POST {titre, annonces[]} | F, P | membre | 201, 303, 409 (autre donneur, déjà dans un lot), 422 (moins de 2) |
| /lots/{id} | GET | H, J (annonces liées ; instantané si dissous) | tous si visible | 200, 304, 404 |
| /lots/{id} | PUT {titre} | F, P | donneur | 200, 403, 412, 428 |
| /lots/{id} | PATCH {statut: DONNE} | F, P | donneur | 200 (lot et annonces d'un bloc), 409, 412, 428 |
| /lots/{id} | DELETE (dissolution) | F, J | donneur | 204, 303, 409 (lot réservé), 412, 428 |
| /lots/{id}/annonces/{annonceId} | PUT, DELETE | F, J | donneur | 204, 303, 409 (règle des 2 annonces), 404 |
| /lots/nouveau, /moi/lots | GET | H ; J pour /moi/lots | membre | 200 |

### 6.4 Favoris, recherches sauvegardées et notifications

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /moi/favoris | GET | H, J (annonces, paginées) | membre | 200, privé |
| /moi/favoris/{annonceId} | GET, PUT, DELETE | F, J | membre | 204 / 404 ; PUT idempotent 201 puis 204 ; 409 (sa propre annonce) |
| /moi/recherches | GET, POST | H (le formulaire est sur /annonces), J, P | membre | 200, 201, 303, 409 (20 au plus), 422 (sans critère) |
| /moi/recherches/{id} | GET, PUT, PATCH {notificationsActives}, DELETE | F, J, P ; lien `resultats` vers /annonces?… | propriétaire | 200, 204, 404 |
| /moi/notifications?nonLues | GET | H, J (paginées) | membre | 200 |
| /moi/notifications | PATCH {lue: true} | F, P | membre | 204 (tout marquer lu) |
| /moi/notifications/{id} | PATCH {lue: true} | F, P | propriétaire | 200, 404 |

### 6.5 Messagerie et réservation

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /annonces/{id}/conversations, /lots/{id}/conversations | POST {message} | F, P | membre autre que le donneur | 201 + Location ; 303 vers la conversation existante ; 409 |
| /moi/conversations | GET | H, J (avec non-lus) | membre | 200, no-store |
| /conversations/{id} | GET | H, J | participants | 200, 404, no-store |
| /conversations/{id} | PATCH {lu: true} | P (envoyé par la page en JavaScript) | participants | 204 : le GET reste sans effet de bord |
| /conversations/{id}/messages | GET, POST | H (fil), F, J, P | participants | 200, 201, 404, 409 (conversation close, compte suspendu) |
| /conversations/{id}/messages/{mid} | GET | J | participants | 200, 404 |
| /annonces/{id}/reservation, /lots/{id}/reservation | GET, PUT {beneficiaire}, DELETE | F, J, P | donneur (PUT), donneur ou bénéficiaire (GET, DELETE) | 200, 204, 404 (privé), 409 (bénéficiaire sans prise de contact) |

### 6.6 Administration

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /admin/utilisateurs?statut | GET | H, J | ADMIN | 200, 403 pour un membre |
| /admin/utilisateurs/{id} | GET, PATCH {statut, motif} | H, F, J, P | ADMIN | 200, 409 (soi-même, autre admin), 422 (motif manquant) |
| /admin/annonces?visibilite, /admin/annonces/{id} | GET, PATCH {visibilite, motif} | H, F, J, P | ADMIN | 200, 409, 422 |
| /admin/journal | GET | H, J | ADMIN | 200 |

L'administrateur masque une annonce (réversible, motif visible de l'auteur) mais ne la modifie jamais. Il suspend un compte, ce qui ferme ses sessions et masque ses annonces sans les modifier. Il n'a pas accès aux conversations. Chaque action est inscrite au journal avec son motif.

## 7. Tests

| Niveau | Outils | Ce qui est vérifié |
|---|---|---|
| Unitaires (29) | JUnit, Mockito | transitions des annonces, permissions, critères de recherche, normalisation des mots-clés, favoris idempotents |
| Intégration (H2) | Spring Boot Test, MockMvc | négociation (HTML, HAL, 406), ETag égal à l'empreinte du corps, 304, 412, 428, en-têtes de cache, matrice des droits (404, 403, 401), CSRF, notifications (dont l'annulation de la publication si elles échouent), lots (dont deux retraits concurrents rendus reproductibles par REQUIRES_NEW), messagerie, réservation, modération, cohérence entre recherche SQL et recherche en mémoire |
| Contraintes SQL | JDBC | 22 cas d'invariants, sur H2 et sur PostgreSQL |
| Fonctionnels | vrai serveur HTTP, client Java | connexion avec CSRF, session stockée en base, déconnexion, suspension qui ferme la session |
| Pages HTML | MockMvc | page d'accueil sans donnée privée pour un visiteur, avatar selon le genre déclaré, catégories, « Mes réservations » ; les 10 listes paginées au-delà de 10 éléments (première, deuxième et dernière page, filtres conservés), limites de saisie (422 et messages, jamais 500 ni 409) |
| Connexion | MockMvc, horloge fixe | limitation par compte + IP, par IP, fin du blocage avec la fenêtre, échecs simultanés, retour sûr après connexion |
| PostgreSQL | Testcontainers (PostgreSQL 17) | migrations, validation du schéma, contraintes, recherche paginée sans doublon, compteurs de connexion sous concurrence |
| Architecture | ArchUnit | pas de cycle, pas de repository dans le web, journal en ajout seul |

Commandes : `./tester.sh` (142 tests, sans Docker) et `./tester.sh postgres` (24 tests en plus).

## 8. Limites connues

- Les notifications sont créées de façon synchrone : la publication s'allonge avec le nombre de recherches correspondantes, et une panne à cette étape annule la publication. C'est un choix assumé à cette échelle ; l'évolution prévue est une boîte d'envoi (outbox) sans toucher à l'événement.
- La correspondance du texte libre ne gère pas les accents (« velo » ne trouve pas « Vélo » dans le titre) ; les mots-clés, eux, sont normalisés.
- Une requête de modification sans jeton CSRF reçoit 403, même pour un visiteur anonyme : Spring Security contrôle le CSRF avant l'authentification.
- Une annonce masquée par la modération peut rester servie par un cache partagé jusqu'à 60 secondes (durée de `max-age`) : staleness bornée, acceptée pour une ressource publique.
- Les annonces n'ont pas de photo : chaque carte montre l'illustration de sa catégorie, présentée comme telle. L'envoi de photos demanderait un stockage de fichiers et des contrôles dédiés.
- Pas encore réalisés (facultatifs) : photos des annonces, signalement d'abus, expiration des réservations, anonymisation d'un compte, envoi d'emails.
