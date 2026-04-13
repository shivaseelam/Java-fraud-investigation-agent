#!/bin/sh
# Maven Wrapper Script
set -e

# Find project base dir
MAVEN_PROJECTBASEDIR="${MAVEN_BASEDIR:-}"
if [ -z "$MAVEN_PROJECTBASEDIR" ]; then
  WDIR=$(pwd)
  while [ "$WDIR" != "/" ]; do
    if [ -d "$WDIR/.mvn" ]; then
      MAVEN_PROJECTBASEDIR="$WDIR"
      break
    fi
    WDIR=$(dirname "$WDIR")
  done
  if [ -z "$MAVEN_PROJECTBASEDIR" ]; then
    MAVEN_PROJECTBASEDIR=$(pwd)
  fi
fi

MAVEN_WRAPPER_PROPERTIES="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.properties"
DISTRIBUTION_URL=$(grep 'distributionUrl' "$MAVEN_WRAPPER_PROPERTIES" | cut -d'=' -f2-)
MAVEN_VERSION=$(echo "$DISTRIBUTION_URL" | grep -o 'apache-maven-[0-9.]*' | head -1 | sed 's/apache-maven-//')
M2_HOME="${M2_HOME:-$HOME/.m2/wrapper/dists/apache-maven-$MAVEN_VERSION}"
MVN_EXEC="$M2_HOME/bin/mvn"

if [ ! -f "$MVN_EXEC" ]; then
  echo "Downloading Maven $MAVEN_VERSION ..."
  mkdir -p "$M2_HOME"
  TMP_ZIP=$(mktemp /tmp/maven-XXXXXX.zip)
  curl -fsSL "$DISTRIBUTION_URL" -o "$TMP_ZIP"
  unzip -q "$TMP_ZIP" -d "$(dirname "$M2_HOME")"
  rm "$TMP_ZIP"
  # Rename extracted folder
  EXTRACTED=$(ls "$(dirname "$M2_HOME")" | grep "apache-maven-$MAVEN_VERSION" | head -1)
  if [ "$(dirname "$M2_HOME")/$EXTRACTED" != "$M2_HOME" ]; then
    mv "$(dirname "$M2_HOME")/$EXTRACTED" "$M2_HOME"
  fi
fi

exec "$MVN_EXEC" "$@"
