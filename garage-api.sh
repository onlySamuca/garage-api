#!/bin/bash
#
# DaaS Garage service shell script
# Copyright (c) 2023-2025 Bernadellius, Inc. or its affiliates.
# All rights reserved
#
# Support: DaaS@bernadellius.com
#
# ATTENTION! READ THIS BEFORE! 
# This script assumes that the JAVA_HOME environment variable is set 
# to a JVM 21 or higher. Make sure this assumption is true BEFORE running it.
# If this is not the case, uncomment the JAVA_HOME variable and set its value 
# to point to the correct Java.
#

JAVA_HOME=/appserver/jvm/java
JAVA_JVM="$JAVA_HOME/bin/java"
MEMORY="-Xms32m -Xmx512m -XX:+UseZGC"
APP_HOME=/
CERTS_HOME=/certs
CERTS_OPT="-Dquarkus.http.ssl.certificate.files=${CERTS_HOME}/daas-cert.pem -Dquarkus.http.ssl.certificate.key-files=${CERTS_HOME}/daas-key.pem"
LOG_PATH="${APP_HOME}/log/garage-api.log"
JAVA_OPT="${MEMORY} -Dapp.environment=development -Duser.timezone=America/Sao_Paulo -Djava.net.preferIPv4Stack=true -jar -Dquarkus.log.console.enable=true -Dquarkus.log.file.path=${LOG_PATH} ${CERTS_OPT}";

cd $APP_HOME

nohup ${JAVA_JVM} ${JAVA_OPT} ${APP_HOME}/bin/garage-api.jar $@ 2>&1 &

exit $?
