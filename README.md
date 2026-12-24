# BTP-Tender

Plateforme intelligente d'analyse, de veille et de gestion des appels d'offres BTP au Maroc.

## Architecture du Monorepo

```text
.
├── infra/                  # Docker Compose (PostgreSQL + pgvector, RabbitMQ, Keycloak)
├── backend/                # API REST Spring Boot 3 (Java 21, Maven)
├── ai-service/             # Microservice IA FastAPI (Python 3.11, OCR, extraction, pgvector)
├── frontend/               # Interface React + Vite + TypeScript + Tailwind CSS
└── .github/workflows/      # Pipeline CI (Maven + Pytest + Vite)
```

---

## Prérequis

- **Docker** & **Docker Compose**
- **Java 21** et **Maven 3.9+**
- **Python 3.11+**
- **Node.js 20+** et **npm**

---

## 1. Démarrer l'infrastructure (`infra/`)

Copier le fichier d'environnement et lancer les services (PostgreSQL avec `pgvector`, RabbitMQ avec interface de management, Keycloak en mode `start-dev`) :

```bash
cd infra
cp .env.example .env
docker compose up -d
```

Services exposés par défaut :
- **PostgreSQL (pgvector:pg16)** : `localhost:5432` (base `btp_tender`, extension `vector` activée automatiquement via `init-db.sql`)
- **RabbitMQ AMQP** : `localhost:5672`
- **RabbitMQ Management UI** : `http://localhost:15672` (`guest` / `guest`)
- **Keycloak (dev)** : `http://localhost:8180` (`admin` / `admin`)

---

## 2. Démarrer le Backend (`backend/`)

```bash
cd backend
mvn spring-boot:run
```

Exécuter les tests unitaires JUnit 5 :

```bash
cd backend
mvn test
```

Endpoints disponibles :
- **API Appels d'Offres** : `http://localhost:8080/api/appels-offres`
- **Swagger UI** : `http://localhost:8080/swagger-ui.html`

> En profil `dev` (actif par défaut), la sécurité OAuth2 est désactivée pour faciliter le développement local. En profil `prod` (`SPRING_PROFILES_ACTIVE=prod`), la validation JWT via Keycloak (`KEYCLOAK_ISSUER_URI`) est activée.

Exemple d'import d'un appel d'offres (publie l'événement `ao.document.uploaded` sur RabbitMQ) :

```bash
curl -X POST http://localhost:8080/api/appels-offres \
  -H "Content-Type: application/json" \
  -d '{
    "reference": "AO-2026-001",
    "objet": "Construction d'\''un lycée technique à Casablanca",
    "organisme": "AREF Casablanca-Settat",
    "secteur": "Bâtiment",
    "localisation": "Casablanca",
    "dateLimite": "2026-12-30T10:00:00",
    "documents": [
      {
        "nomFichier": "cps.pdf",
        "type": "CPS",
        "estScanne": false
      }
    ]
  }'
```

---

## 3. Démarrer le Service IA (`ai-service/`)

```bash
cd ai-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

Exécuter les tests Pytest :

```bash
cd ai-service
pytest
```

Endpoint de santé :
- **Healthcheck** : `GET http://localhost:8000/health`

---

## 4. Démarrer le Frontend (`frontend/`)

```bash
cd frontend
npm install
npm run dev
```

Application accessible sur `http://localhost:5173` (le proxy Vite redirige `/api` vers `http://localhost:8080`).

Build de production :

```bash
cd frontend
npm run build
```

---

## Workflow Git

- **`dev`** est la branche officielle de développement (branche par défaut du dépôt).
- Tout développement part de `dev` via une branche dédiée (`feature/<nom>`, `fix/<nom>`), puis est fusionné dans `dev` par **Pull Request**.
- **`main`** est protégée et réservée aux releases validées par **Pull Request depuis `dev`** (aucun push direct sur `main`, au moins 1 approbation requise et vérifications CI vertes).

