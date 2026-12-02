@echo off
chcp 65001 >nul
rem Focus calendar launcher
cd /d %~dp0

set "JAVAC=javac"
set "JAVA=java"
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
    if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"
)
javac -version >nul 2>nul || set "JAVAC=%USERPROFILE%\.jdks\temurin-24\bin\javac.exe"
java -version >nul 2>nul || set "JAVA=%USERPROFILE%\.jdks\temurin-24\bin\java.exe"

echo Compiling...
"%JAVAC%" -encoding UTF-8 -d out calendar\Main.java calendar\model\*.java calendar\service\*.java calendar\ui\*.java calendar\utils\*.java
if errorlevel 1 (
    echo Compile failed. JDK 17+ is required.
    pause
    exit /b 1
)

echo Starting...
"%JAVA%" -cp out calendar.Main