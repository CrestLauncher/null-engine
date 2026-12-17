#!/bin/sh
#
# Gradle start up script for POSIX generated for NULL Engine.
# Note: gradle/wrapper/gradle-wrapper.jar must be generated locally once with:
#   gradle wrapper --gradle-version 8.8
#

APP_HOME=$( cd "$( dirname "$0" )" && pwd )
DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'
CLASSPATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ ! -f "$CLASSPATH" ]; then
    echo "ERROR: $CLASSPATH not found." >&2
    echo "Generate the wrapper jar once with: gradle wrapper --gradle-version 8.8" >&2
    exit 1
fi

if [ -n "$JAVA_HOME" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi

if [ ! -x "$JAVACMD" ] && ! command -v "$JAVACMD" >/dev/null 2>&1; then
    echo "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH." >&2
    exit 1
fi

exec "$JAVACMD" $DEFAULT_JVM_OPTS -Dorg.gradle.appname=gradlew -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
