#!/bin/bash

#!/bin/zsh

cd "$HOME/code/CS240/chess" || exit 1

M2_REPO="$HOME/.m2/repository"
DEPENDENCIES="$(find "$M2_REPO" -type f -name '*.jar' -print | paste -sd: -)"

COMPILE_CP="out/production/shared:$DEPENDENCIES"
RUN_CP="out/production/client:out/production/shared:$DEPENDENCIES"

javac -d out/production/client \
  -cp "$COMPILE_CP" \
  client/src/main/java/ui/*.java \
  client/src/main/java/client/*.java \
  client/src/main/java/controller/*.java \
  client/src/main/java/model/*.java

java -cp "$RUN_CP" client.ClientMain

