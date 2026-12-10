#!/bin/bash

set -e
cd "$(dirname "$0")"

compose_files=(-f docker-compose.yml)
if [ "$#" -eq 1 ] && [ "$1" = "--redis" ]; then
    compose_files+=(-f docker-compose.redis.yml)
elif [ "$#" -ne 0 ]; then
    printf 'Usage: %s [--redis]\n' "$0" >&2
    exit 2
fi

env_files=(--env-file .env.example)
if [ -f .env ]; then
    env_files+=(--env-file .env)
fi

exec docker compose "${env_files[@]}" "${compose_files[@]}" up --build -d --wait
