#!/usr/bin/env bash
# Creates the git-ignored .env with a random database password. Never overwrites an existing file.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
env_file="$root/.env"

if [[ -e "$env_file" ]]; then
    echo ".env already exists; leaving it unchanged."
    exit 0
fi

umask 077
{
    cat "$root/.env.example"
    echo "ENERGYHUB_DB_PASSWORD=$(openssl rand -hex 24)"
} > "$env_file"
echo "Created $env_file (permissions 600)."
