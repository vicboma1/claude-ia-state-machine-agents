#!/usr/bin/env bash
#
# Ejecuta la suite de tests por el mismo camino que el CI.
#
# Este script invocaba `./mvnw test`, y en el repo no hay wrapper de Maven: fallaba siempre.
# Tampoco serviria `mvn test` a secas, porque el proyecto compila con release 21 y el JDK del
# host puede ser anterior (aqui es 11). docker-compose.yml existe precisamente para fijar
# Maven 3.9.6 sobre Temurin 21, y es lo que usa .github/workflows/ci.yml. Un solo camino de
# ejecucion, sin divergencia entre local y CI.
#
# Uso:
#   .claude/tools/test.sh                          # toda la suite
#   .claude/tools/test.sh -Dtest=CsvWriterTest     # una sola clase
#   .claude/tools/test.sh -Dtest='*Csv*#*unicode*' # un metodo concreto

set -euo pipefail

# Resuelto desde la ubicacion del script y no desde el cwd: el original asumia que se invocaba
# desde la raiz del repo, asi que fallaba al lanzarlo desde cualquier subdirectorio.
repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$repo_root"

if ! docker compose version >/dev/null 2>&1; then
    echo "ERROR: se requiere Docker con Compose v2." >&2
    echo "       El JDK del host no basta: el proyecto exige Java 21 (<release>21</release>)." >&2
    echo "       Alternativa: instalar un JDK 21 y ejecutar  mvn -B clean test" >&2
    exit 1
fi

echo "Ejecutando tests en Maven 3.9.6 / Temurin 21 (contenedor), desde $repo_root"

# Los argumentos se propagan a Maven para poder acotar la ejecucion.
exec docker compose run --rm app mvn -B clean test "$@"
