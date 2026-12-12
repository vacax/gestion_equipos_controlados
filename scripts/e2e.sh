#!/usr/bin/env bash
# Pruebas end-to-end: levanta la app + MySQL con Docker Compose en un proyecto y puerto aparte,
# ejecuta ./gradlew e2eTest contra ellos y lo destruye todo al terminar (con o sin errores).
#
# Uso:   scripts/e2e.sh [argumentos extra de gradle, p. ej. --tests '*Roles*']
# Variables opcionales: GEC_E2E_PORT (18080), GEC_E2E_PROJECT (gec-e2e), GEC_E2E_NO_BUILD=1 (no reconstruir la imagen).
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

PROYECTO="${GEC_E2E_PROJECT:-gec-e2e}"
PUERTO="${GEC_E2E_PORT:-18080}"
ARTEFACTOS="build/e2e-artifacts"
COMPOSE=(docker compose -p "$PROYECTO")

# Credenciales temporales: viven solo en el entorno de este proceso (no se toca .env).
aleatorio() { head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n'; }
export GEC_PORT="$PUERTO"
export GEC_DB_ROOT_PASSWORD="$(aleatorio)"
export GEC_DB_PASSWORD="$(aleatorio)"
export GEC_ADMIN_USERNAME="admin-e2e"
export GEC_ADMIN_PASSWORD="$(aleatorio)"

mkdir -p "$ARTEFACTOS"
rm -rf "${ARTEFACTOS:?}"/*

limpiar() {
  local codigo=$?
  mkdir -p "$ARTEFACTOS"
  "${COMPOSE[@]}" logs --no-color app > "$ARTEFACTOS/app.log" 2>&1 || true
  "${COMPOSE[@]}" down -v --remove-orphans > /dev/null 2>&1 || true
  exit "$codigo"
}
trap limpiar EXIT

inicio=$SECONDS
echo "==> Levantando el stack ($PROYECTO, puerto $PUERTO)"
ARGS_UP=(up -d --wait --wait-timeout 300)
[ "${GEC_E2E_NO_BUILD:-0}" = "1" ] || ARGS_UP+=(--build)
"${COMPOSE[@]}" "${ARGS_UP[@]}"
echo "==> Stack listo en $((SECONDS - inicio)) s"

echo "==> Ejecutando e2eTest"
set +e
./gradlew e2eTest -Dgec.baseUrl="http://localhost:$PUERTO" "$@"
codigo=$?
set -e
echo "==> e2eTest terminó con código $codigo (total $((SECONDS - inicio)) s)"
exit "$codigo"
