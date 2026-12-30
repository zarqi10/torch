@rem Gradle wrapper launcher script for Windows (TouchBridge)
@if "%DEBUG%"=="" @echo off
setlocal

set APP_HOME=%~dp0
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if exist "%CLASSPATH%" (
    if defined JAVA_HOME (
        set JAVACMD=%JAVA_HOME%\bin\java.exe
    ) else (
        set JAVACMD=java.exe
    )
    "%JAVACMD%" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
    exit /b %ERRORLEVEL%
)

where gradle >nul 2>nul
if %ERRORLEVEL%==0 (
    echo Notice: gradle-wrapper.jar not found; delegating to system gradle.
    gradle %*
    exit /b %ERRORLEVEL%
)

echo Error: Neither gradle\wrapper\gradle-wrapper.jar nor a system 'gradle' binary was found. 1>&2
echo Run 'gradle wrapper --gradle-version 8.9' or use the included GitHub Actions workflow. 1>&2
exit /b 1
