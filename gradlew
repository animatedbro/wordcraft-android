#!/bin/sh
# Minimal Gradle wrapper launcher script.
# Regenerate gradle/wrapper/gradle-wrapper.jar locally with: gradle wrapper
APP_HOME="$(cd "$(dirname "$0")" && pwd -P)"
JAVACMD="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if [ ! -f "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" ]; then
  echo "gradle-wrapper.jar not found. Run 'gradle wrapper' or invoke 'gradle' directly." >&2
  exit 1
fi
exec "$JAVACMD" -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
