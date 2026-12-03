@echo off
setlocal enabledelayedexpansion

set MAVEN_VERSION=3.9.9
set MAVEN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip
set WRAPPER_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%
set MAVEN_BIN=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd

if exist "%MAVEN_BIN%" goto run_wrapper

where mvn >nul 2>nul
if !errorlevel! equ 0 (
    mvn %*
    exit /b !errorlevel!
)

echo [mvnw] Downloading Apache Maven %MAVEN_VERSION%...
if not exist "%WRAPPER_DIR%" mkdir "%WRAPPER_DIR%"
set ZIP_PATH=%WRAPPER_DIR%\apache-maven-%MAVEN_VERSION%-bin.zip
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference = 'SilentlyContinue'; Invoke-WebRequest -Uri '%MAVEN_URL%' -OutFile '%ZIP_PATH%'; Expand-Archive -Path '%ZIP_PATH%' -DestinationPath '%WRAPPER_DIR%' -Force; Remove-Item '%ZIP_PATH%'"
if not exist "%MAVEN_BIN%" (
    echo [mvnw] Failed to download Maven %MAVEN_VERSION%.
    exit /b 1
)

:run_wrapper
call "%MAVEN_BIN%" %*
exit /b !errorlevel!
