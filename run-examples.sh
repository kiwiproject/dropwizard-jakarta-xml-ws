#!/usr/bin/env bash
#
# Builds and runs the example application. Stop it with Ctrl-C.

set -euo pipefail

cd "$(dirname "$0")"

module=dropwizard-jakarta-xml-ws-example

mvn -B -q package dependency:build-classpath \
    -DskipTests \
    -Dmdep.outputFile=target/classpath.txt

exec java \
    -cp "$module/target/classes:$(cat "$module/target/classpath.txt")" \
    org.kiwiproject.dropwizard.jakarta.xml.ws.example.JakartaXmlWsExampleApplication \
    server "$module/config.yaml"
