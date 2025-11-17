#!/bin/sh

java -jar target/proxy.jar &
PROXY=$!
sleep 5
java -jar target/server.jar &
SERVER=$!
sleep 5
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt
kill "$SERVER" "$PROXY" 2>/dev/null || true
wait "$SERVER" "$PROXY" 2>/dev/null || true

java -jar target/proxy.jar &
PROXY=$!
sleep 5
java -jar target/server.jar --server-cache &
SERVER=$!
sleep 5
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt --server-cache
kill "$SERVER" "$PROXY" 2>/dev/null || true
wait "$SERVER" "$PROXY" 2>/dev/null || true

java -jar target/proxy.jar &
PROXY=$!
sleep 5
java -jar target/server.jar &
SERVER=$!
sleep 5
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt --client-cache
kill "$SERVER" "$PROXY" 2>/dev/null || true
wait "$SERVER" "$PROXY" 2>/dev/null || true
