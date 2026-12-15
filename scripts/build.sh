#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
npm --prefix frontend ci
npm --prefix frontend run test
npm --prefix frontend run build
mvn -f backend/pom.xml clean verify
