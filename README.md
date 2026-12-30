# TicketHub

Application web de gestion des tickets d'une société. Les utilisateurs sont organisés en équipes et en profils. L'authentification repose sur Keycloak, le frontend Vue 3 s'appuie sur un backend Spring Boot. Un service de Machine Learning suggère la priorité d'un ticket à partir de son texte.

## Application en ligne

| Service | Adresse |
|---|---|
| Application | https://tickethub-nb.onrender.com |
| API (documentation OpenAPI) | https://tickethub-nb-backend.onrender.com/swagger-ui.html |
| Keycloak | https://tickethub-nb-keycloak.onrender.com |
| Service ML | https://tickethub-nb-ml.onrender.com/health |

Hébergement gratuit Render : le premier chargement peut prendre 1 à 2 minutes (voir « Limites connues »).

## Identifiants de test

| Utilisateur | Mot de passe | Profil | Équipe | Particularité |
|---|---|---|---|---|
| root | `Test123!` | super_user | – | voit et gère tout |
| lina | `Test123!` | team_admin | Support | gère son équipe |
| karim | `Test123!` | agent | Support | permission `tickets.delete` |
| sofia | `Test123!` | agent | Réseau | aucune permission |

## Stack

- **Frontend** : Vue 3, Vue Router, keycloak-js, Vite, Vitest
- **Backend** : Spring Boot 3 (Java 21), Spring Security (resource server OAuth2), Spring Data JPA, Flyway, springdoc-openapi
- **Authentification** : Keycloak 26
- **Base de données** : PostgreSQL 17
- **Machine Learning** : Python 3.12, FastAPI, scikit-learn
- **Infrastructure** : Docker, Docker Compose, nginx, GitHub Actions, Render

## Lancer le projet en local

Prérequis : Docker et Docker Compose.

1. Créer le fichier `.env` à la racine à partir de l'exemple :
   ```bash
   cp .env.example .env
   ```
2. Lancer toute l'application avec une seule commande :
   ```bash
   docker compose up -d --build
   ```
3. Attendre que le backend soit `healthy` :
   ```bash
   docker compose ps
   ```

| Service | Adresse locale |
|---|---|
| Application | http://localhost:5173 |
| Keycloak (console admin) | http://localhost:8080 |
| Backend + Swagger | http://localhost:8081/swagger-ui.html |
| Mailpit (emails) | http://localhost:8025 |

Au premier démarrage :
- Keycloak importe automatiquement le realm `tickethub` (dossier `keycloak/`) avec les utilisateurs de test.
- Flyway crée le schéma et charge le jeu de démonstration : 3 équipes, les utilisateurs de test et une cinquantaine de tickets.
- Les emails (création de compte, mot de passe oublié) arrivent dans Mailpit.

### Développement sans Docker pour l'application

```bash
docker compose up -d postgres keycloak mailpit
cd backend && ./mvnw spring-boot:run
cp frontend/.env.example frontend/.env
cd frontend && npm install && npm run dev
cd ml && python3 -m venv .venv && .venv/bin/pip install -r requirements.txt && .venv/bin/python train.py && .venv/bin/uvicorn app:app --port 8000
```

### Lancer les tests

```bash
cd backend && ./mvnw verify          # 80 tests, sans instance Keycloak (Testcontainers pour PostgreSQL)
cd frontend && npm test              # 11 tests de composants
cd ml && .venv/bin/python -m pytest  # 6 tests (API + seuil de qualité du modèle)
```

## Matrice des droits

| Action | super_user | team_admin | agent |
|---|---|---|---|
| Tableau de bord (statistiques) | ✅ | ✅ | ✅ |
| Profil | ✅ | ✅ | ✅ |
| Page Équipes : liste, recherche, création, modification, suppression logique | ✅ | ❌ | ❌ |
| Désigner le Team Admin d'une équipe | ✅ | ❌ | ❌ |
| Voir une équipe et ses membres | ✅ toutes | ✅ la sienne | ❌ |
| Ajouter / modifier / retirer un membre | ✅ (agent ou team admin) | ✅ agents de son équipe | ❌ |
| Voir les tickets | ✅ toutes les équipes | ✅ son équipe | ✅ son équipe |
| Créer un ticket | ✅ (choisit l'équipe) | ✅ son équipe | ✅ son équipe |
| Modifier un ticket, changer son statut | ✅ | ✅ son équipe | ✅ son équipe |
| Assigner un ticket | ✅ à un agent de l'équipe | ✅ à un agent de l'équipe | ✅ à lui-même seulement |
| Supprimer un ticket (suppression logique) | uniquement avec la permission `tickets.delete` | | |
| Suggestion de priorité | ✅ | ✅ | ✅ |

Les pages et actions réservées sont cachées dans le menu **et** refusées par le backend, y compris par URL directe (403). Tout accès hors périmètre, par exemple en changeant un identifiant dans l'URL, est refusé et tracé dans les logs (`Access denied: ...`).

## Choix techniques

**Sécurité**
- Les rôles applicatifs (`super_user`, `team_admin`, `agent`) sont des rôles de realm Keycloak. La permission `tickets.delete` est un rôle du client `tickethub-api`.
- Le backend valide les jetons JWT avec les clés publiques de Keycloak (JWKS) et applique lui-même toutes les règles de périmètre : le frontend ne fait que cacher ce qui n'est pas autorisé.
- Le frontend utilise le flux Authorization Code avec PKCE. Le jeton est rafraîchi automatiquement ; si la session expire, un écran propose de se reconnecter.
- La création et la désactivation des comptes passent par l'API d'administration de Keycloak (client `tickethub-admin` en client credentials).

**Backend**
- Architecture en couches : controller, service, repository, DTO.
- Schéma versionné avec Flyway ; Hibernate vérifie seulement que les entités correspondent (`ddl-auto: validate`).
- Suppression logique (`deleted_at`) pour les équipes, les utilisateurs et les tickets : un ticket supprimé disparaît des listes et des statistiques mais reste en base.
- Verrou optimiste (`@Version`) sur les tickets : si deux agents s'assignent le même ticket en même temps, un seul réussit (409 pour l'autre).
- Transitions de statut contrôlées : Ouvert → En cours (il faut un agent assigné), En cours → Terminé, Terminé → En cours. Toute autre transition renvoie 400.
- Filtres, recherche, tri et pagination avec les `Specification` de Spring Data.
- Erreurs renvoyées dans un format JSON unique (`ApiError`).
- Documentation OpenAPI consultable dans le navigateur (Swagger UI).

**Frontend**
- Vue 3 sans bibliothèque de composants ni de graphiques : les barres du tableau de bord sont en CSS.
- Les menus viennent du backend (`/api/me`), selon le profil de l'utilisateur.

**Docker et CI**
- Une seule commande `docker compose up` lance Keycloak, PostgreSQL, Mailpit, le backend, le frontend et le service ML.
- Le frontend est servi par nginx, qui transmet `/api` au backend.
- Health checks : `/actuator/health` pour le backend, `/health` pour le service ML.
- Toute la configuration passe par des variables d'environnement, sans adresse ni secret dans le code.
- GitHub Actions compile les trois projets et lance tous les tests à chaque push.

**Déploiement (Render)**
- Tout est décrit dans `render.yaml` (Blueprint) : base PostgreSQL, Keycloak, backend, service ML et frontend (site statique).
- Les secrets (secret du client `tickethub-admin`, mot de passe admin Keycloak) sont générés par Render et ne sont pas dans le dépôt. Le fichier du realm lit le secret depuis une variable d'environnement.
- Déploiement automatique à chaque push sur `main`, seulement après la réussite des tests (`autoDeployTrigger: checksPass`).
- Les emails en ligne passent par Brevo (SMTP gratuit). La clé SMTP est enregistrée uniquement dans le Keycloak en ligne.

## Choix d'interprétation du sujet

- Un agent n'a pas accès à la page Équipe (403).
- Les « tickets ouverts » d'une équipe sont les tickets au statut Ouvert uniquement.
- Un agent ne peut s'assigner un ticket qu'à lui-même ; si le ticket est déjà pris par un autre agent, la réponse est 409.
- Le super_user n'a pas la permission `tickets.delete` : la suppression dépend uniquement de cette permission.
- Une équipe est créée sans Team Admin ; on le désigne ensuite parmi ses membres actifs.
- Retirer un membre désactive son compte Keycloak et le supprime logiquement. Recréer le même identifiant renvoie donc 409.
- Les statistiques du tableau de bord sont les mêmes pour tous les profils et ne contiennent aucun titre ni description de ticket.

## Service de suggestion de priorité

**Données**
- Aucun jeu de données n'a été fourni avec le sujet : j'ai utilisé l'IA pour m'aider à écrire le script `ml/data/generate_dataset.py`.
- Il génère 800 tickets synthétiques en français (titre, description, priorité), avec une graine fixe : l'entraînement est reproductible.
- Répartition : Basse 25 %, Normale 40 %, Haute 23 %, Critique 12 %. Environ 7 % des tickets sont volontairement mal classés et 25 % mélangent deux niveaux, pour que le problème ne soit pas trop facile.

**Entraînement** (`ml/train.py`)
- Prétraitement adapté au français : minuscules, suppression des accents et des mots vides (le, de, merci...).
- TF-IDF sur les mots et les paires de mots.
- Deux modèles comparés sur 20 % des données mises de côté.
- Déséquilibre entre priorités : `class_weight="balanced"` pour la régression logistique ; Naive Bayes complémentaire est conçu pour les classes déséquilibrées.

| Modèle | F1 macro | Critique (P / R) | Haute (P / R) | Normale (P / R) | Basse (P / R) |
|---|---|---|---|---|---|
| Régression logistique | 0,875 | 0,71 / 0,89 | 0,81 / 0,79 | 0,97 / 0,91 | 0,97 / 0,97 |
| **Naive Bayes complémentaire (gardé)** | **0,927** | 0,82 / 0,95 | 0,89 / 0,89 | 0,98 / 0,94 | 0,97 / 0,97 |

P = précision, R = rappel. Le modèle gardé et ses mesures sont enregistrés dans `ml/model/` (version `1.0.0`).

**API**
- `POST /suggest` : priorité suggérée, confiance entre 0 et 1, mots qui ont le plus pesé, version du modèle.
- Aucune suggestion si la confiance est sous le seuil `SUGGEST_THRESHOLD` (0,5 par défaut).
- `GET /health`.
- Le backend expose `POST /api/tickets/suggest` (super_user, team_admin, agent) et limite l'appel au service à 2 secondes : en cas de dépassement ou d'erreur, la réponse arrive sans suggestion avec « suggestion indisponible ».
- Dans le formulaire de création, la priorité suggérée s'affiche pendant la saisie et reste modifiable avant l'envoi.

**Limites du modèle**
- Les données sont synthétiques : les résultats (F1 0,927) sont meilleurs que ce qu'on obtiendrait avec de vrais tickets.
- Le modèle reconnaît surtout les mots qui décrivent l'impact (« bloqué », « plus personne », « pas urgent »). Avec un vocabulaire qu'il n'a jamais vu, il ne propose rien plutôt que de deviner.

## Limites connues

- **Hébergement gratuit Render** : les services s'endorment après 15 minutes sans visite ; le premier chargement prend environ 1 minute par service. Pendant le réveil du service ML, le formulaire affiche « suggestion indisponible ».
- **Base de données gratuite** : elle expire 30 jours après sa création (fin janvier 2027).
- **Mémoire** : 512 Mo par service ; Keycloak est configuré avec une mémoire Java réduite pour tenir dans cette limite.
- **Emails en ligne** : Render gratuit bloque les ports SMTP habituels ; les emails passent par Brevo sur le port 2525 (300 emails par jour). En local, ils arrivent dans Mailpit.
- **Service ML en ligne** : les services gratuits de Render ne peuvent pas recevoir de trafic privé, donc le backend appelle le service ML par son adresse publique. En local (Docker Compose), il n'est pas exposé et seul le backend peut l'appeler.
- **Swagger en ligne** : la documentation est consultable ; le bouton « Authorize » est configuré pour le local.
- **Messages d'erreur** : les messages renvoyés par le backend sont en anglais.
- **Historique Git** : une ancienne version du realm contenait le secret du client `tickethub-admin`. Ce secret n'est plus utilisé nulle part : en ligne, Render en a généré un nouveau.
