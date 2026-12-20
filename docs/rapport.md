# Don & Vous : rapport du TP Web serveur

Binôme : Ayoub Allili et Saad Belmouden

Master 2 informatique, TP Web serveur (Yannick Loiseau)

## 1. Le projet en bref

Don & Vous est une plateforme de dons d'objets entre particuliers. Un membre publie des annonces avec un titre, une description, l'état de l'objet, une date de publication, une zone géographique, un mode de remise et des mots-clés. Il peut regrouper plusieurs objets dans un lot, et il organise le don avec les personnes intéressées par la messagerie interne. Les visiteurs cherchent et filtrent les annonces. Les membres ont en plus des favoris et des recherches sauvegardées, qui les préviennent quand une nouvelle annonce correspond. Un administrateur modère les annonces et les comptes.

L'application est autonome (Spring Boot, Tomcat embarqué). Elle sert deux représentations sur les mêmes URL : des pages HTML rendues côté serveur par Thymeleaf pour les navigateurs, et du HAL+JSON (Spring HATEOAS) pour les autres clients, qu'il s'agisse d'une SPA, d'une application mobile ou d'un outil en ligne de commande. L'en-tête `Accept` décide.

## 2. Architecture

### 2.1 Vue d'ensemble

Le code est un monolithe modulaire : un paquet Java par fonctionnalité, découpé en trois couches.

- `domaine` contient les entités JPA, les énumérations, les objets de valeur et les interfaces de repository Spring Data. Les règles métier sont dans les méthodes des entités (`Annonce.reserverPour`, `Lot.dissoudre`…), jamais dans des setters.
- `application` contient les services transactionnels, un par cas d'utilisation, et les classes de permissions.
- `web` contient les contrôleurs (un pour le HTML et un pour l'API, par ressource), les représentations et les assembleurs de liens HAL.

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
| commun | sécurité, erreurs (problem+json), ETag, cache, configuration web | aucun module |
| compte | inscription, connexion, profils, suspension | commun |
| annonce | annonces, catégories, recherche, événement AnnoncePubliee | compte |
| lot | lots, dissolution, statut recopié sur les annonces | annonce, compte |
| favori | favoris | annonce, compte |
| recherche | recherches sauvegardées, notifications | annonce, compte |
| messagerie | conversations et messages | annonce, lot, compte |
| reservation | réservation d'une annonce ou d'un lot, page « Mes réservations » | annonce, lot, messagerie, compte |
| administration | modération et journal | annonce, compte |
| accueil | page d'accueil HTML (présentation, catégories, derniers dons, activité du membre) | annonce, favori, recherche, messagerie |
| demo | données de démonstration, chargées seulement avec le profil `dev` | annonce, compte, lot, messagerie, recherche |

Les modules ne forment aucun cycle. Le module `annonce`, par exemple, ne connaît ni les lots ni les notifications : il publie un événement que le module `recherche` écoute (Observer), et une annonce ne garde du lot que son identifiant. Des tests ArchUnit vérifient ces règles à chaque build.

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

- Rien n'est gardé en mémoire d'une requête à l'autre. Spring Session JDBC stocke les sessions en base, et avec elles le jeton CSRF : n'importe quelle instance peut traiter n'importe quelle requête, et le répartiteur n'a pas besoin d'affinité de session. Il dispose d'une sonde, `/actuator/health`.
- Derrière un reverse proxy, l'application utilise `server.forward-headers-strategy=native` (valve Tomcat). Seuls les proxys de confiance (`server.tomcat.remoteip.internal-proxies`) peuvent poser `X-Forwarded-*` ; sans cette restriction, un client pourrait falsifier l'hôte des liens HAL.
- Les pages et ressources publiques consultées sans session partent en `public, max-age` : un cache placé dans le reverse proxy peut les servir sans solliciter l'application (voir § 5).
- Les fichiers statiques sont versionnés par empreinte de contenu et servis avec `public, max-age=31536000` (un an) : leur URL change dès que leur contenu change.
- Les compteurs d'échecs de connexion sont eux aussi en base, donc communs à toutes les instances (voir § 5).

### 2.4 Interface

Les pages sont rendues côté serveur, sans framework JavaScript. Il y a une seule feuille de style et un petit script d'amélioration progressive (menu repliable, menu du compte, état du bouton de favori, défilement des conversations) ; les pages fonctionnent aussi sans lui. La présentation reprend les codes des petites annonces de la presse locale : une manchette, des colonnes séparées par des filets, des annonces numérotées, et un tampon « Réservée » ou « Donnée ». C'est le mot du tampon qui donne l'information, la couleur ne fait qu'accompagner. Les contrastes atteignent au moins 5,5:1, le focus clavier reste visible, et la mise en page s'adapte à la largeur : les annonces passent de trois colonnes à deux sous 980 pixels, puis à une seule sous 640 pixels. Les illustrations (catégories, avatars, états vides) sont des fichiers SVG locaux, et l'application sert elle-même les polices Archivo et Source Sans 3 (licence SIL OFL, `static/fonts/OFL-*.txt`), ce qui respecte la CSP `default-src 'self'`. Le bandeau d'un membre affiche son nom et un avatar choisi d'après le genre qu'il a déclaré, neutre s'il n'en a pas déclaré. Ce genre n'apparaît nulle part ailleurs.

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
| recherche_sauvegardee (+ recherche_mot_cle) | critères (catégorie comprise), alertes actives | unique (propriétaire, nom) |
| notification | recherche, annonce, lue | unique (recherche, annonce) |
| conversation | annonce ou lot, donneur, demandeur, dates de lecture | voir ci-dessous |
| message | conversation, auteur, contenu, date | aucune |
| action_moderation | admin, action, cible, motif, date | journal en ajout seul |
| spring_session(_attributes) | sessions HTTP partagées | schéma fourni par Spring Session |
| tentative_connexion | échecs de connexion par clé (IP, compte, compte + IP) et début de fenêtre | clé primaire = clé ; purgée toutes les heures |

Le modèle sépare quatre notions : l'état physique de l'objet (de NEUF à POUR_PIECES), la disponibilité de l'annonce (DISPONIBLE, RESERVEE, DONNEE, RETIREE), sa visibilité, qui relève de la modération, et le statut du compte. Retirer une annonce est un retrait logique : aucune donnée référencée n'est supprimée.

Quand c'est possible, la base protège elle-même les invariants importants. Nous avons exécuté les contraintes suivantes sur H2 et sur PostgreSQL 17, et un test les vérifie sur les deux :

- une annonce ne peut rejoindre qu'un lot de son propre auteur, grâce à la clé étrangère composite `(lot_id, auteur_id) → lot(id, donneur_id)` ;
- une conversation porte sur exactement un sujet (`CHECK`), son donneur est l'auteur du sujet (clés étrangères composites), on ne converse pas avec soi-même, et il n'existe qu'une conversation par couple (sujet, demandeur) ;
- une annonce réservée hors lot a un bénéficiaire, différent de l'auteur. Une annonce de lot n'en a pas, car le bénéficiaire d'un lot est porté par le lot seul.

Les règles qui portent sur plusieurs lignes sont garanties par le code Java, avec des tests : au moins 2 annonces par lot, le même statut pour toutes les annonces d'un lot, un auteur de message qui participe à la conversation, et pas de favori sur sa propre annonce.

## 4. Démarche

1. Nous avons commencé par analyser le sujet, en séparant les exigences explicites, les règles qui s'en déduisent et les améliorations facultatives. Les ambiguïtés ont été tranchées et justifiées : la zone est le département, « envoi possible » inclut la main propre, les notifications sont internes, etc.
2. La conception a été relue de façon critique avant d'écrire du code. Ces relectures ont corrigé plusieurs erreurs : une exemption CSRF dangereuse avec HTTP Basic, un ETag calculé à partir de `@Version` (faux pour une représentation), une dépendance circulaire entre annonces et lots, et un GET qui modifiait l'état.
3. Nous avons vérifié au lieu de supposer. Les versions ont été contrôlées sur Maven Central. Le comportement de Spring a été lu dans son code source (filtre d'ETag, `checkNotModified`, CSRF différé et masqué, index des sessions JDBC). Les contraintes SQL ont été exécutées sur H2 et sur PostgreSQL avant d'écrire le schéma.
4. Le développement a avancé module par module, chacun de bout en bout : domaine, service, API, pages, tests. Le module Annonce, terminé en premier (HTML, HAL, ETag, If-Match, tests), a servi de modèle aux autres.
5. Les tests ont tourné en continu : 145 tests sur H2 et 24 sur PostgreSQL, tous verts.
6. Le code a été relu, et seuls les défauts confirmés ont été corrigés, chacun avec un test.
7. Chacun travaillait sur une branche par membre et par sujet (`prenom/sujet`), intégrée dans `main` l'une après l'autre. Avant d'intégrer sa partie, chacun vérifiait que celle de l'autre compilait et passait les tests.

## 5. Mécanismes HTTP communs à toutes les ressources

### 5.1 Négociation de contenu

Chaque URL a un contrôleur HTML (`produces=text/html`) et un contrôleur API (`produces=application/hal+json, application/json`), qui appellent le même service. Un navigateur demande `text/html` explicitement. Sans préférence (`*/*` ou pas d'`Accept`), le serveur répond en HAL. Un type impossible donne 406 et un corps au mauvais format 415. Les pages qui existent seulement en HTML, comme `GET /connexion` et `GET /inscription`, répondent donc 406 à un client sans préférence ; un navigateur n'est pas concerné. Les erreurs levées par les contrôleurs sont négociées de la même façon : `application/problem+json` (RFC 9457) pour l'API, une page HTML pour le site. Trois erreurs arrivent avant tout contrôleur : URL inconnue (404), méthode non permise (405) et `Content-Type` refusé (415). Elles gardent le JSON par défaut de Spring Boot (`timestamp`, `status`, `error`, `path`), avec le bon code HTTP.

### 5.2 Hypermédia

La racine `GET /` décrit l'API, avec les liens `annonces` (templatisé), `lots`, `connexion`, `csrf`, etc. Chaque représentation porte ses liens de navigation, et seulement les liens d'action que l'utilisateur courant a le droit d'utiliser (`modifier`, `donner`, `retirer`, `reservation`, `contacter`, `favori`, `moderer`…). Ces liens sont calculés par les mêmes classes de permissions que celles qui autorisent les opérations.

### 5.3 Relations d'action et méthodes

HAL ne transporte pas la méthode HTTP : c'est la relation qui la fixe.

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

### 5.4 Formulaires HTML

Les formulaires envoient PUT, PATCH et DELETE grâce à un champ caché `_method`. Un POST réussi répond toujours par une redirection 303 See Other (Post/Redirect/Get).

### 5.5 Requêtes conditionnelles

- Pour la validation en GET, un ETag fort est posé sur les réponses, et `If-None-Match` donne 304. Les pages et les collections reçoivent l'empreinte de leur corps (`ShallowEtagHeaderFilter`). Les ressources modifiables de l'API reçoivent un ETag calculé par le même convertisseur HAL que la réponse ; un test vérifie qu'il est égal à l'empreinte exacte des octets envoyés.
- Pour la concurrence optimiste (PUT, PATCH, DELETE de l'API), `If-Match` est obligatoire, sinon la réponse est 428. Il est comparé à la représentation actuelle, et la réponse est 412 si elle a changé. Le `@Version` JPA couvre ensuite l'intervalle jusqu'au commit : une modification concurrente donne aussi 412. Les formulaires HTML transmettent la version dans un champ caché, et un conflit donne 409.
- `Last-Modified` n'est pas utilisé. Nous avons préféré un seul validateur, mais exact ; de toute façon, `If-None-Match` l'emporte sur `If-Modified-Since`.

### 5.6 En-têtes de cache

| Situation | Cache-Control |
|---|---|
| ressource publique, visiteur anonyme | `public, max-age=60` (30 pour les collections) |
| ressource publique, utilisateur connecté (API) | `private, no-cache` (revalidation par ETag) |
| page HTML d'un utilisateur connecté | `no-store` (contient un jeton CSRF masqué différemment à chaque requête) |
| données privées : /moi et ses listes, conversations, réservations, administration | `no-store` |

Toutes les réponses portent `Vary: Accept, Cookie`. Une page publique consultée sans session ne contient ni jeton CSRF ni donnée personnelle, et elle ne crée pas de session : un cache peut donc la partager.

### 5.7 Sécurité

L'authentification passe par un seul mécanisme, la session, pour tous les clients. La protection CSRF s'applique donc partout, sans exception. Un client API lit le jeton sur `GET /csrf` et le renvoie dans `X-CSRF-TOKEN` ; le jeton change à la connexion, en même temps que l'identifiant de session. Sans session, un navigateur est redirigé vers `/connexion` et un client API reçoit 401 avec un problem+json.

Les droits sont vérifiés à trois niveaux : les règles d'URL, `@PreAuthorize` sur le service d'administration, et un contrôle de propriété dans chaque service. Ce dernier passe par des requêtes limitées au propriétaire, qui répondent 404 pour une ressource privée d'autrui et 403 pour une ressource publique sur laquelle on n'a pas le droit d'agir.

Les mots de passe sont hachés avec BCrypt et font de 12 caractères à 72 octets ; au-delà, BCrypt ignorerait la fin du mot de passe. L'en-tête CSP est strict (aucun script en ligne). Suspendre un compte supprime ses sessions en base, donc sur toutes les instances.

### 5.8 Limitation des tentatives de connexion

Trois compteurs d'échecs sont tenus en base, sur une fenêtre fixe de 15 minutes, et sont donc communs à toutes les instances : 5 échecs pour un compte depuis une même adresse IP, 30 pour une adresse IP tous comptes confondus, 50 pour un compte toutes adresses confondues. Au-delà, la tentative est refusée sans que le mot de passe soit vérifié. L'API répond 429 avec `Retry-After`, le navigateur revient au formulaire avec un message. Le blocage cesse avec la fenêtre : un compte n'est jamais verrouillé définitivement. Grâce au compteur compte + IP, le titulaire peut se connecter depuis chez lui pendant qu'une autre adresse est bloquée, et une connexion réussie n'efface que ce compteur, pas celui de l'adresse. L'incrément est une seule instruction SQL, qui ne perd rien en cas d'échecs simultanés (vérifié sur H2 et PostgreSQL).

### 5.9 Limitation des inscriptions

Une adresse IP a droit à 10 inscriptions par quart d'heure, réussies ou non. Elles sont comptées dans la même table et par le même code que les connexions (`CompteurTentatives`). Au-delà, l'API répond 429 avec `Retry-After`, et le navigateur revient au formulaire avec un message.

Après la connexion, le visiteur revient à l'annonce ou au lot qu'il consultait. Le paramètre `retour` n'accepte que `/annonces/{id}` et `/lots/{id}`, ce qui empêche toute redirection ouverte.

## 6. Ressources : URL, méthodes et représentations

Légende : H = text/html, J = application/hal+json (et application/json), F = formulaire HTML (`_method` pour PUT, PATCH, DELETE), P = corps JSON (merge-patch accepté pour PATCH).

### 6.1 Racine, compte et profils

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| / | GET | J (liens de l'API) ; H : page d'accueil (personnalisée pour un membre) | tous | 200 |
| /csrf | GET | JSON {headerName, token} | tous | 200, no-store |
| /inscription | GET, POST | H (formulaire), F ; J en POST | visiteur | 201 + Location, 303, 409 (email pris), 422, 429 (trop d'inscriptions) |
| /connexion | GET, POST | H ; POST formulaire pour tous | tous | 204 (API), 303 (HTML), 401, 429 (trop d'échecs) |
| /deconnexion | POST | aucune | connecté | 204 (API), 303 (HTML) |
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
| /moi/recherches | GET, POST | H, F (le formulaire est sur /annonces), J, P | membre | 200, 201, 303, 409 (20 au plus), 422 (sans critère) |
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
| /conversations/{id}/messages | GET ; POST | J ; F, P (le fil HTML est affiché par /conversations/{id}) | participants | 200, 201, 404, 409 (conversation close, compte suspendu) |
| /conversations/{id}/messages/{mid} | GET | J | participants | 200, 404 |
| /annonces/{id}/reservation, /lots/{id}/reservation | GET, PUT {beneficiaire}, DELETE | F, J, P | donneur (PUT), donneur ou bénéficiaire (GET, DELETE) | 200, 204, 404 (privé), 409 (bénéficiaire sans prise de contact) |

### 6.6 Administration

| URL | Méthodes | Représentations | Accès | Réponses |
|---|---|---|---|---|
| /admin/utilisateurs?statut | GET | H, J | ADMIN | 200, 403 pour un membre |
| /admin/utilisateurs/{id} | GET, PATCH {statut, motif} | H, F, J, P | ADMIN | 200, 409 (soi-même, autre admin), 422 (motif manquant) |
| /admin/annonces?visibilite, /admin/annonces/{id} | GET, PATCH {visibilite, motif} | H, F, J, P | ADMIN | 200, 409, 422 |
| /admin/journal | GET | H, J | ADMIN | 200 |

L'administrateur peut masquer une annonce, de façon réversible et avec un motif que l'auteur voit, mais il ne la modifie jamais. Il peut suspendre un compte : ses sessions sont fermées et ses annonces ne sont plus consultables par le public, sans que leur contenu ni leur visibilité changent. Il n'a pas accès aux conversations. Chacune de ses actions est inscrite au journal avec son motif.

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

Commandes : `./tester.sh` (145 tests, sans Docker) et `./tester.sh postgres` (24 tests en plus).

## 8. Limites connues

- Les notifications sont créées de façon synchrone. La publication d'une annonce dure donc plus longtemps quand beaucoup de recherches correspondent, et une panne à cette étape annule la publication. Nous l'acceptons à cette échelle ; l'évolution prévue est une boîte d'envoi (outbox), sans toucher à l'événement.
- La recherche en texte libre ne gère pas les accents : « velo » ne trouve pas « Vélo » dans un titre. Les mots-clés, eux, sont normalisés.
- L'inscription signale un email déjà utilisé (409), pour que le message reste clair. Quelqu'un pourrait s'en servir pour savoir quels emails ont un compte ; la limite de 10 inscriptions par adresse IP et par quart d'heure le freine. Une vraie correction demanderait une confirmation par email, que le projet n'a pas.
- Une requête de modification sans jeton CSRF reçoit 403, même venant d'un visiteur anonyme, parce que Spring Security contrôle le CSRF avant l'authentification.
- Une annonce masquée par la modération peut encore être servie par un cache partagé pendant 60 secondes au plus (la durée du `max-age`). Ce retard borné nous paraît acceptable pour une ressource publique.
- Les annonces n'ont pas de photo : la page d'une annonce montre l'illustration de sa catégorie, présentée comme telle. Envoyer des photos demanderait un stockage de fichiers et des contrôles dédiés.
- Sans en-tête `Accept`, les pages qui existent seulement en HTML (`/connexion`, `/inscription`) répondent 406, car le serveur choisit HAL par défaut.
- Les erreurs 404 (URL inconnue), 405 et 415 renvoyées avant tout contrôleur n'utilisent pas le format `problem+json`, mais le JSON par défaut de Spring Boot.
- Restent à faire, et sont facultatifs : photos des annonces, signalement d'abus, expiration des réservations, anonymisation d'un compte, envoi d'emails.
