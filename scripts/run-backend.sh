#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../backend"
mkdir -p data
mvn spring-boot:run
