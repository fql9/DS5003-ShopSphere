@echo off
cd /d "%~dp0..\backend"
if not exist data mkdir data
call mvn spring-boot:run
