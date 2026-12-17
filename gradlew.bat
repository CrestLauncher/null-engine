@rem
@rem Gradle startup script for Windows generated for NULL Engine.
@rem Note: gradle\wrapper\gradle-wrapper.jar must be generated locally once with:
@rem   gradle wrapper --gradle-version 8.8
@rem
@if "%DEBUG%"=="" @echo off
setlocal enabledelayedexpansion

set DIRNAME=%~dp0
set APP_HOME=%DIRNAME%
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if not exist "%CLASSPATH%" (
    echo ERROR: %CLASSPATH% not found. 1>&2
    echo Generate the wrapper jar once with: gradle wrapper --gradle-version 8.8 1>&2
    exit /b 1
)

if defined JAVA_HOME (
    set JAVA_EXE=%JAVA_HOME%\bin\java.exe
) else (
    set JAVA_EXE=java.exe
)

"%JAVA_EXE%" %DEFAULT_JVM_OPTS% -Dorg.gradle.appname=gradlew.bat -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
endlocal
