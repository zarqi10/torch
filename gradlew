#!/bin/sh
# Gradle wrapper launcher script for TouchBridge.
# If gradle/wrapper/gradle-wrapper.jar is missing (e.g. fresh offline checkout),
# falls back to a system `gradle` installation when available.

APP_HOME=$( cd -P "$( dirname "$0" )" && pwd )
CLASSPATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ -f "$CLASSPATH" ]; then
    if [ -n "$JAVA_HOME" ]; then
        JAVACMD="$JAVA_HOME/bin/java"
    else
        JAVACMD="java"
    fi
    exec "$JAVACMD" -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
elif command -v gradle >/dev/null 2>&1; then
    echo "Notice: gradle-wrapper.jar not found; delegating to system gradle."
    exec gradle "$@"
else
    echo "Error: Neither gradle/wrapper/gradle-wrapper.jar nor a system 'gradle' binary was found." >&2
    echo "Run 'gradle wrapper --gradle-version 8.9' or use the included GitHub Actions workflow." >&2
    exit 1
fi
