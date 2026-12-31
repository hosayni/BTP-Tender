# Guide de Déploiement VM Azure — BTP-Tender (Branche `dev`)

Ce guide réutilise la VM Azure existante (qui hébergeait SmartLogistics) pour déployer **BTP-Tender** depuis la branche **`dev`** via Docker Hub et GitHub Actions ([deploy-dev.yml](../.github/workflows/deploy-dev.yml)).

---

## 1. Nettoyer les anciens conteneurs SmartLogistics sur la VM

Connectez-vous en SSH à la VM Azure et arrêtez proprement l'ancienne stack :

```bash
cd /opt/smartlogistics
docker compose -f docker-compose.prod.yml down
# Optionnel : pour supprimer aussi les anciens volumes et libérer le disque
# docker compose -f docker-compose.prod.yml down -v

# Nettoyer les images/réseaux inutilisés
docker system prune -af
```

---

## 2. Préparer `/opt/btp-tender` sur la VM (branche `dev`)

```bash
sudo mkdir -p /opt/btp-tender && sudo chown "$USER:$USER" /opt/btp-tender
git clone -b dev https://github.com/hosayni/BTP-Tender.git /opt/btp-tender
cd /opt/btp-tender

cp infra/.env.dev.example infra/.env.dev
nano infra/.env.dev   # Renseigner DOCKERHUB_USERNAME et tous les mots de passe
```

> Les bases de données (`postgres:5432`), RabbitMQ (`5672`/`15672`), backend (`8080`) et service IA (`8000`) restent liés à `127.0.0.1`. Seul le **frontend Nginx** (`FRONTEND_PORT=80`) et **Keycloak** (`KEYCLOAK_PORT=8180`) sont exposés.

Premier démarrage manuel (une fois les images `:dev` publiées sur Docker Hub) :

```bash
cd /opt/btp-tender
docker compose -f infra/docker-compose.dev.yml --env-file infra/.env.dev pull
docker compose -f infra/docker-compose.dev.yml --env-file infra/.env.dev up -d
```

---

## 3. Configurer GitHub Actions (Secrets & Variables)

Dans **GitHub → `hosayni/BTP-Tender` → Settings → Secrets and variables → Actions** :

### Secrets requis
- `DOCKERHUB_USERNAME` : compte Docker Hub (ex. `hosayni`)
- `DOCKERHUB_TOKEN` : Access Token Docker Hub
- `VM_HOST` : IP publique de la VM Azure
- `VM_USER` : utilisateur SSH (ex. `azureuser`)
- `VM_SSH_KEY` : clé privée SSH utilisée pour se connecter à la VM
- `VM_PORT` *(optionnel, défaut `22`)*

### Variables de dépôt (optionnelles)
- `ENABLE_AUTO_DEPLOY` : activé par défaut (mettre à `false` uniquement pour mettre en pause le déploiement automatique après chaque succès de `BTP-Tender CI` sur `dev`)
- `DEPLOY_PATH` *(optionnel, défaut `/opt/btp-tender`)*

Vous pouvez aussi déclencher un déploiement manuellement depuis **Actions → Deploy to Dev VM (Azure) → Run workflow**.

---

## 4. Passage en production (`main`) plus tard

Une fois le projet terminé et validé sur `dev` :
1. Créer `infra/docker-compose.prod.yml` (avec `IMAGE_TAG=latest`, `SPRING_PROFILES_ACTIVE=prod` et Caddy/HTTPS).
2. Créer `.github/workflows/deploy-prod.yml` écoutant la branche **`main`** au lieu de **`dev`**.
