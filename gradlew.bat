@rem Minimal Gradle wrapper launcher script for Windows.
@rem Regenerate gradle\wrapper\gradle-wrapper.jar locally with: gradle wrapper
@echo off
setlocal
set DIRNAME=%~dp0
if not exist "%DIRNAME%gradle\wrapper\gradle-wrapper.jar" (
  echo gradle-wrapper.jar not found. Run "gradle wrapper" or invoke "gradle" directly. 1>&2
  exit /b 1
)
java -classpath "%DIRNAME%gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
