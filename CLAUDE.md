# Echo Migrant — version CDA (Spring Boot + Angular + PostgreSQL)

Journal numérique sur les migrations. Réécriture Java du projet Laravel/React d'origine
(dossier parent `../`, dépôt git séparé — ne pas le modifier) pour le stage CDA à l'AFPA.
Dépôt GitHub : `odybieneugene/echo-migrant-CDA`. L'utilisateur parle français : répondre en français.

## Lancer le projet (Windows, sans Docker pour backend/frontend)

PostgreSQL tourne dans Docker (conteneur `echo_migrant_java_db`, port **5433**, pas 5432 —
le 5432 est pris par un autre projet, `mediatheque-db`).

```powershell
# Backend -> http://localhost:8081/api
cd backend
$env:DB_PORT='5433'; mvn spring-boot:run

# Frontend -> http://localhost:4300
cd frontend
npx ng serve --port 4300
```

Compte admin créé automatiquement au démarrage : `admin@echomigrant.local` / `ChangeMoi123!`.
Tout lancer en Docker (dev) : `docker compose up --build` depuis ce dossier.
**Stack de production** : `cp .env.example .env` (vrais secrets), puis
`docker compose -f docker-compose.prod.yml --env-file .env up -d --build` → site sur `HTTP_PORT` (80 par défaut).
nginx (image `frontend/Dockerfile`, `frontend/nginx.conf`) sert l'Angular compilé et relaie `/api` et `/uploads`
au backend ; base et backend ne sont pas exposés. `.env` n'est jamais commité (`.gitignore`).
Guide serveur complet (VPS, Caddy/HTTPS, sauvegardes testées, mises à jour) : `DEPLOIEMENT.md`.
En prod nginx écoute sur `HTTP_BIND=127.0.0.1` : un port publié par Docker contourne UFW.

Tests (H2 en mémoire, pas besoin de PostgreSQL) : `cd backend; mvn test`.

Données de démo : `scripts/demo/import-articles-laravel.sql` importe les 9 articles du projet
Laravel d'origine (images dans `scripts/demo/images/`). Rejouable sans doublon ; mode d'emploi en tête du fichier.
Ce n'est pas une migration Flyway (contenu de démo, pas pour la prod). La base MySQL d'origine
(conteneur `echo_migrant_db`, port 3307, root/root) est normalement arrêtée.

### Pièges connus de cet environnement
- **Seul JDK 26 est installé** (le projet cible Java 21). Le `pom.xml` contient donc :
  `lombok.version=1.18.48`, `maven.compiler.proc=full` (sinon Lombok ne tourne pas depuis JDK 23)
  et `argLine=-Dnet.bytebuddy.experimental=true` (Mockito). Ne pas les retirer.
- **PC à 8 Go de RAM, souvent saturé** : les serveurs lancés en arrière-plan par Claude Code
  peuvent être tués faute de mémoire. Limiter le heap si besoin :
  `mvn spring-boot:run "-Dspring-boot.run.jvmArguments=-Xmx384m"`.
- Le port **8090** est pris par un autre programme du PC (il répond 501) : choisir un autre port pour tout test ponctuel.
- Arrêter un serveur **uniquement par son PID** (port en écoute → PID → `Stop-Process`), jamais avec un filtre large
  (`taskkill /FI ...`) : ça peut tuer `ng serve`, le backend de dev ou d'autres programmes.
- curl de Git Bash est un programme Windows : dans `-F "x=@fichier"`, utiliser un chemin **relatif** (un chemin
  `/c/...` échoue avec « curl: (26) Failed to open/read local data »).
- Secrets générés avec `openssl` sous Windows : la sortie se termine par `

` → retirer `
` (`tr -d '

'`).
  Le profil prod refuse désormais un secret contenant un caractère invisible.
- Si `ng` est introuvable ou que des types `@angular/*` manquent : `node_modules` est corrompu,
  le supprimer et faire `npm ci`.

## Architecture

### Backend (`backend/`, package `com.echomigrant`)
- `controller/` REST sous `/api/*` → `service/` (logique article/auth/fichiers) → `repository/` (Spring Data JPA) → `entity/`.
- `dto/` : records Java (`XxxRequest` en entrée, `XxxDto`/`XxxResponse` en sortie avec `from(entity)`).
- Schéma géré **uniquement par Flyway** (`src/main/resources/db/migration`, `ddl-auto: validate`).
  Toute modif de schéma = nouvelle migration (`V9__...sql` pour la prochaine), ne jamais éditer une migration déjà appliquée.
- Sécurité : JWT stateless (`security/JwtUtil`, `JwtAuthenticationFilter`), règles d'URL dans
  `config/SecurityConfig`, droits fins via `@PreAuthorize` sur chaque méthode de contrôleur.
  Rôles : `admin`, `journaliste`, `redacteur`, `lecteur` (table `roles`, authorities `ROLE_XXX`).
- **Jetons dans des cookies `HttpOnly`** (`security/SessionCookie`, `Secure`, `SameSite=Strict`), **jamais dans le corps**
  des réponses (`AuthResponse` = `user` + `expiration` (fin de session) + `expirationAcces`) :
  - accès : JWT de **15 min** (`app.jwt.expiration-ms`), cookie `echo_migrant_session`, `Path=/api` ;
  - rafraîchissement : 256 bits aléatoires, cookie `echo_migrant_refresh`, `Path=/api/auth`, session de **7 jours** max
    (`app.auth.duree-session`, la rotation ne la prolonge pas). Table `jetons_rafraichissement` (V8) : **empreinte SHA-256**
    seulement. `service/SessionService` : `ouvrir`, `rafraichir` (rotation, `SELECT … FOR UPDATE` en SQL natif car `@Lock`
    génère `FOR NO KEY UPDATE`, inconnu de H2), `fermer`, `fermerToutes`. Jeton déjà remplacé présenté à nouveau → vol
    probable → toutes les sessions de l'utilisateur fermées, sauf dans les 60 s (`delai-grace-rafraichissement`) si son
    remplaçant est actif (deux onglets) : nouvel accès seulement. `SessionInvalideException` → 401 + cookies effacés.
  - `POST /api/auth/refresh` (exige `X-Requested-With`), `POST /api/auth/logout` (révoque en base + efface les cookies).
    Changer son mot de passe ferme toutes les sessions et en rouvre une pour l'appareil utilisé.
  Le filtre accepte aussi `Authorization: Bearer` (prioritaire : tests, futur client mobile).
  Anti-CSRF : avec le cookie, une requête POST/PUT/PATCH/DELETE n'est authentifiée que si elle porte l'en-tête
  `X-Requested-With` (sinon anonyme → 401). `app.auth.cookie-secure` (`COOKIE_SECURE`, défaut `true`, forcé en prod).
  Tests : le jeton se lit dans le cookie (`getResponse().getCookie(SessionCookie.NOM)`), puis s'envoie en `Bearer`.
- **Anti force brute** (`security/LimiteurConnexions`, appelé par `AuthService.login(request, ip)`) : 5 échecs pour un
  couple email + IP ou 20 pour une IP → 429 + `Retry-After` pendant 15 min (`app.connexion.*`). Compteurs en mémoire,
  partagés par tous les tests du contexte : un test qui provoque des échecs de connexion doit utiliser **ses propres IP**
  (`.with(r -> { r.setRemoteAddr("198.51.100.x"); return r; })`). En prod, l'IP vient de `X-Forwarded-For`
  (`forward-headers-strategy: framework`) : sans ça, tous les clients auraient l'IP de nginx et 20 échecs bloqueraient tout le monde.
- L'inscription publique (`/api/auth/register`) donne **toujours** le rôle `lecteur`
  (un test d'intégration le vérifie) — ne jamais laisser le client choisir son rôle.
  Seul l'admin change les rôles (`PUT /api/utilisateurs/{id}/roles`, onglet « Utilisateurs » du dashboard) ;
  `UtilisateurService` empêche de retirer son propre rôle admin, de supprimer son compte, et garde au moins un admin.
- `/api/auth/**` est `permitAll` dans `SecurityConfig` : toute route de `AuthController` qui exige d'être connecté
  (`/me`, `PUT /password`) doit porter `@PreAuthorize("isAuthenticated()")`, sinon l'utilisateur injecté est null (500).
  Changement de mot de passe : mot de passe actuel vérifié, erreur en **400** (un 401 déconnecterait le front).
- `exception/GlobalExceptionHandler` : erreurs JSON `ApiError` ; accès refusé → 401 si anonyme, 403 si connecté.
  Pour refuser un accès dans le code (ex. « pas votre ressource »), lever `AccessDeniedException("message")` :
  jamais `BadRequestException` ni `ResponseEntity.status(403)` sans corps.
  Erreurs du client (JSON invalide, id non numérique, route inconnue…) → 4xx explicites ; le 500 générique
  loggue l'exception et ne renvoie **jamais** son message (pas de fuite de détails internes).
- `config/DataInitializer` crée l'admin par défaut s'il n'en existe aucun.
- **Profil `prod`** (`SPRING_PROFILES_ACTIVE=prod`, `application-prod.yml`) : aucun secret n'a de valeur par défaut
  (variable manquante → l'appli ne démarre pas) et `config/ProductionConfigValidator` refuse les secrets faibles ou
  de dev (JWT < 32 caractères ou contenant « changeme », mot de passe admin < 12 ou connu, `DB_PASSWORD` connu).
  Les `@Value` n'ont pas de valeur par défaut dans le code : les défauts de dev sont **uniquement** dans `application.yml`.
  Il refuse aussi un secret contenant un caractère invisible (`
` d'un `.env` au format Windows).
  En prod `UPLOADS_BASE_URL` est vide → URLs d'images relatives (`/uploads/...`) servies via nginx.
- Images d'articles : upload multipart, stockées dans `uploads/` (`service/FileStorageService`).

### Frontend (`frontend/`, Angular 18 standalone + Bootstrap)
- `src/app/pages/` : home, actualites, article-detail, login, mon-compte (`authGuard` : connecté), dashboard (protégé par `roleGuard` : admin/journaliste/redacteur).
- Menu (`components/navbar`) : « À la Une » + rubriques Actualités / Reportages / Enquêtes, chacune liée à la catégorie
  **du même nom** (garanties par `V5__categories_du_menu.sql`) : ne pas renommer ces catégories en base. Catégorie absente →
  la rubrique mène à tous les articles. Page `actualites` : filtres `?categorie=ID`, `?q=texte` et `?page=N` (à partir de 1) lus depuis l'URL,
  envoyés à `GET /api/articles/recherche` (public, `page` à partir de 0, `taille` 1–50, réponse `PageResponse`) :
  filtrage et pagination côté serveur.
- `src/app/core/` : `services/` (appels API), `guards/`, `interceptors/auth.interceptor.ts`, `models/models.ts`.
- Le front ne voit **jamais** les jetons (cookies `HttpOnly`) : l'intercepteur met `withCredentials: true` et l'en-tête
  `X-Requested-With` sur les appels à l'API uniquement. `localStorage` ne garde que `echo_migrant_user`,
  `echo_migrant_session_fin` et `echo_migrant_acces_fin` ; session expirée nettoyée au démarrage (`AuthService.estEncoreValide`).
  Accès qui expire dans < 30 s → `AuthService.rafraichir()` (un seul appel partagé) **avant** la requête : sinon une route
  publique (brouillon en prévisualisation) répondrait comme à un anonyme (404) sans 401 pour déclencher le rafraîchissement.
  401 alors que connecté → rafraîchir puis rejouer une fois ; échec → `logout()` + `/login?session=expiree`.
  Les routes `/auth/login|register|refresh|logout` ne déclenchent jamais de rafraîchissement.
- **CSP** dans `nginx.conf` (`script-src 'self'`, `connect-src 'self'`…) : pas de script inline ni de ressource externe
  hors Google Fonts. `"inlineCritical": false` dans `angular.json` est **obligatoire** (sinon un attribut `onload`
  bloqué par la CSP laisse le site sans CSS). Une nouvelle ressource externe = l'ajouter à la CSP.
- `app.config.ts` enregistre la locale `fr-FR` (sans elle, les pipes `date` plantent : NG0701).
- URL de l'API : `environment.ts` = prod (`/api`, relatif, derrière nginx) ; `environment.development.ts` = dev
  (`http://localhost:8081/api`), substitué par `fileReplacements` (angular.json). Aucun `localhost` ailleurs dans le code.

## Règles métier et pièges du code
- `GET /api/articles/{id}` (public) : un brouillon ou un article sans statut renvoie 404, sauf pour
  admin/journaliste/redacteur (prévisualisation). Les articles `archive` restent lisibles par lien direct.
  Tout accès à un article par son id passe par `ArticleService.getVisibleOrThrow(id, utilisateur)`.
- Un article a **toujours** un statut : enregistré sans `statutId` (création ou ancien article sans statut) il devient
  `brouillon` (`ArticleService.applyRequest`, migration V6 pour les anciens) ; le formulaire du dashboard présélectionne brouillon.
- `GET /api/commentaires?articleId=X` est public (si l'article est visible) ; sans `articleId` : admin uniquement.
  On ne peut commenter qu'un article visible.
- Newsletter (`newsletter_inscriptions`, migration V4, distincte de `abonnements` = formules payantes) :
  `POST /api/newsletter` public et **idempotent** (même réponse 200 si l'email existe déjà : pas de fuite
  « cet email est inscrit », pas de doublon ; email normalisé trim + minuscules) ; liste/suppression admin.
- Droits sur les articles : admin et journaliste modifient tout et suppriment ; un **rédacteur** crée,
  ne modifie que **ses** articles (`ArticleService.verifierDroitDeModification`, 403) et ne supprime pas.
  Le dashboard masque les boutons selon les mêmes règles (`peutModifier`/`peutSupprimer`).
- Comptes de démo (un par rôle, mot de passe `DemoEcho2026!`, ou `Demo2026!` pour ceux créés avant la règle des
  12 caractères) : `python scripts/demo/creer-comptes-demo.py` (rejouable, ne change pas le mot de passe d'un compte existant).
- Mots de passe choisis par l'utilisateur : `@MotDePasseRobuste` (`security/`) = 12 caractères minimum, 72 octets maximum
  (limite de BCrypt) ; à mettre sur tout nouveau champ de mot de passe d'un DTO. Côté front : `Validators.minLength(12)`.
- Recherche : colonne `articles.texte_recherche` (titre + résumé en minuscules sans accents, migration V7),
  recalculée par `Article` (`@PrePersist`/`@PreUpdate`). Un `INSERT` SQL direct doit la recalculer
  (voir la fin de `scripts/demo/import-articles-laravel.sql`), sinon l'article est introuvable par la recherche.
- Un seul article « en vedette » à la fois (`ArticleService.retirerVedetteDesAutres`).
- `open-in-view: false` : une relation `LAZY` lue dans un DTO hors transaction plante
  (LazyInitializationException → 500). Charger la relation avec `@EntityGraph` ou construire le DTO dans un service `@Transactional`.
- Ne pas charger une table entière (`findAll()`) pour chercher une ligne : écrire une méthode de
  repository ciblée (`existsBy…`, `findBy…True`…). `findAll()` reste normal pour les routes « liste ».

## Intégration continue
`.github/workflows/ci.yml` (GitHub Actions, à chaque push/PR sur `main`) : `mvn verify` sur **Java 21**,
tests front (`ng test` en Chrome headless) + build de prod (échoue s'il contient `localhost:8081`),
puis images Docker + `nginx -t`. Suivi : onglet Actions du dépôt (badge dans le README).
Tests front : `cd frontend; npx ng test --watch=false --browsers=ChromeHeadless`.

## Tests (`backend/src/test`)
- Profil `test` : H2 mode PostgreSQL, Flyway désactivé, tables créées par Hibernate,
  rôles et statuts insérés par `src/test/resources/test-data.sql` (à compléter si un test a besoin d'autres données de référence).
- Tests d'intégration MockMvc (`@SpringBootTest` + `@ActiveProfiles("test")`) : un fichier par sujet
  (auth, visibilité des articles, commentaires, accès aux ressources, vedette). Le contexte et la base H2
  sont partagés entre classes : chaque test crée ses propres données (emails uniques) et n'asserte que sur elles.
- Compte admin disponible en test : `admin@echomigrant.local` / `ChangeMoi123!` (créé par `DataInitializer`).
- Toute correction de bug s'accompagne d'un test qui échouait avant la correction.
