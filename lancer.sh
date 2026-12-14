#!/usr/bin/env bash
# Lance Don & Vous.
#   ./lancer.sh          profil dev : H2 en mémoire, compte admin et données de démonstration
#   ./lancer.sh prod     profil prod : PostgreSQL (DB_URL, DB_USER, DB_PASSWORD obligatoires)
set -euo pipefail
cd "$(dirname "$0")"

source ./scripts/java.sh

PROFIL="${1:-dev}"
if [[ "$PROFIL" == "prod" ]]; then
  : "${DB_URL:?Définissez DB_URL, par exemple jdbc:postgresql://localhost:5432/donetvous}"
  : "${DB_USER:?Définissez DB_USER}"
  : "${DB_PASSWORD:?Définissez DB_PASSWORD}"
fi

echo "Démarrage (profil $PROFIL) sur http://localhost:${PORT:-8080}"
exec ./mvnw -B -q spring-boot:run -Dspring-boot.run.profiles="$PROFIL" \
  -Dspring-boot.run.arguments="--server.port=${PORT:-8080}"
