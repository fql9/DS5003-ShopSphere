@echo off
cd /d "%~dp0..\backend"
if not exist data mkdir data
if exist mvnw.cmd (
  call mvnw.cmd spring-boot:run
) else (
  call mvn spring-boot:run
)
