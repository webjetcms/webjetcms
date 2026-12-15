#!/bin/bash

set -e

# change the current directory to the directory of the script
cd "$(dirname "$0")" || exit

# set image name and version
IMAGE_NAME_PREFIX="webjetcms"
IMAGE_VERSION="local"
# default project name, if not found in settings.gradle
PROJECT_NAME="default-project-name"

# parse project name from settings.gradle
SETTINGS_GRADLE_FILE="../settings.gradle"
PROPERTY_KEY="rootProject.name"
PROPERTY_VALUE=$(grep "^$PROPERTY_KEY" "$SETTINGS_GRADLE_FILE"|cut -d"'" -f2)
PROJECT_NAME=${PROPERTY_VALUE:-$PROJECT_NAME}

# override image version if provided
if [ -n "$1" ]; then
  echo "overriding IMAGE_VERSION with ${1}"
  IMAGE_VERSION=$1
fi

build_image() {
  local variant=$1
  local war_file=$2
  local image_tag="${IMAGE_NAME_PREFIX}/${PROJECT_NAME}-${variant}:${IMAGE_VERSION}"
  if [ ! -f "../$war_file" ]; then
    printf 'Missing WAR archive: %s\n' "$war_file" >&2
    exit 1
  fi
  echo "building image ${image_tag}"
  docker build \
    --build-arg "WAR_FILE=${war_file}" \
    -t "${image_tag}" \
    -f Dockerfile ../
}

admin_war=${WAR_FILE:-build/libs/${PROJECT_NAME}.war}
if [ -z "$WAR_FILE" ] && [ -f "../build/libs/${PROJECT_NAME}-plain.war" ]; then
  admin_war="build/libs/${PROJECT_NAME}-plain.war"
fi
build_image admin "$admin_war"

# Basecms also has a separately prepared public WAR.
if [ "$PROJECT_NAME" != webjetcms ]; then
  build_image public "build/libs/${PROJECT_NAME}-public.war"
fi
