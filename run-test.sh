#!/bin/sh
set -eu
mkdir -p out
javac -d out src/main/java/com/example/media/MediaDeliveryService.java src/test/java/com/example/media/MediaDeliveryServiceTest.java
java -cp out com.example.media.MediaDeliveryServiceTest

