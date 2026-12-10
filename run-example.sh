#!/bin/sh
set -eu
mkdir -p out
javac -d out src/main/java/com/example/media/MediaDeliveryService.java
java -cp out com.example.media.MediaDeliveryService "$1"

