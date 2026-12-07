@echo off
rem Gera java-api\target\projecterp-api.jar (precisa do JDK 25; ex.: C:\SCRIPT\tools\jdk-25.0.5+8)
cd /d %~dp0
if not defined JAVA_HOME if exist "C:\SCRIPT\tools\jdk-25.0.5+8" set "JAVA_HOME=C:\SCRIPT\tools\jdk-25.0.5+8"
call mvnw.cmd -B -q package -DskipTests
