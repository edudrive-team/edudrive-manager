#!/usr/bin/env bash
# Démarre l'API avec les variables de .env. Usage : bash scripts/start-backend.sh [dev|gmail]
set -euo pipefail

fail() {
  echo "Erreur : $*" >&2
  exit 1
}

profile="${1:-dev}"
case "$profile" in
  dev | gmail) ;;
  *) fail "profil inconnu « $profile ». Usage : bash scripts/start-backend.sh [dev|gmail]" ;;
esac

cd "$(dirname "${BASH_SOURCE[0]}")/.."

[ -f .env ] || fail "fichier .env introuvable à la racine du dépôt. Le créer avec : cp .env.example .env, puis le remplir."

set -a
source .env
set +a

if [ "$profile" = gmail ]; then
  [ -n "${SMTP_PASSWORD:-}" ] || fail "SMTP_PASSWORD est vide. Y mettre le mot de passe d'application Google dans .env (voir README, « Emails réels (Gmail) »)."
  [ -n "${SMTP_USERNAME:-}" ] || fail "SMTP_USERNAME est vide. Y mettre l'adresse Gmail dans .env."
  [ -n "${MAIL_FROM:-}" ] || fail "MAIL_FROM est vide. Y mettre l'adresse d'expédition dans .env."
fi

# Les migrations des membres ne sont pas toujours fusionnées dans l'ordre de leurs horodatages.
export SPRING_FLYWAY_OUT_OF_ORDER=true
export SPRING_PROFILES_ACTIVE="$profile"

echo "Démarrage de l'API avec le profil $profile..."
cd backend
exec ./mvnw.cmd spring-boot:run
