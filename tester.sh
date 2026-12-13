#!/usr/bin/env bash
# Lance les tests.
#   ./tester.sh             tests unitaires, d'intégration et fonctionnels sur H2 (sans Docker)
#   ./tester.sh postgres    en plus, les tests sur un vrai PostgreSQL via Testcontainers (Docker requis)
set -euo pipefail
cd "$(dirname "$0")"

source ./scripts/java.sh

if [[ "${1:-}" == "postgres" ]]; then
  # OrbStack et Colima n'exposent pas toujours /var/run/docker.sock : on indique le socket s'il existe.
  if [[ -z "${DOCKER_HOST:-}" ]]; then
    for socket in "$HOME/.orbstack/run/docker.sock" "$HOME/.colima/default/docker.sock" "$HOME/.docker/run/docker.sock"; do
      if [[ -S "$socket" ]]; then export DOCKER_HOST="unix://$socket"; break; fi
    done
  fi
  exec ./mvnw -B verify -Ppostgres
fi
exec ./mvnw -B verify
