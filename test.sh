#!/bin/sh
# Core tests, no Minecraft needed. Usage: sh test.sh path/to/gson.jar
set -e
out=$(mktemp -d)
javac -cp "$1" -d "$out" src/main/java/dev/vibe/client/core/*.java test/CoreTest.java
java -cp "$out:$1" CoreTest
