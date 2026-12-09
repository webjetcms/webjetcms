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
  local image_tag="${IMAGE_NAME_PREFIX}/${PROJECT_NAME}-${variant}:${IMAGE_VERSION}"
  echo "building image ${image_tag}"
  docker build \
    --build-arg "ARTIFACT_NAME=${PROJECT_NAME}" \
    --secret id=GPR_USER,env=GPR_USER \
    --secret id=GPR_API_KEY,env=GPR_API_KEY \
    --target "runtime-${variant}" \
    -t "${image_tag}" \
    -f Dockerfile ../
}

build_image admin

# Core produces the standard WAR. Basecms also produces a public WAR.
if [ "$PROJECT_NAME" != webjetcms ]; then
  build_image public
fi
