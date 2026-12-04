#!/bin/bash

set -e

M2_REPO="$HOME/.m2/repository"
DEPENDENCIES="$(find "$M2_REPO" -type f -name '*.jar' -print | paste -sd: -)"

javac -d out/production/client \
  -cp "out/production/shared:$DEPENDENCIES" \
  client/src/main/java/ui/*.java \
  client/src/main/java/client/*.java \
  client/src/main/java/controller/*.java \
  client/src/main/java/model/*.java

RUN_CP="out/production/client:out/production/shared:$DEPENDENCIES"
exec java -cp "$RUN_CP" client.ClientMain

