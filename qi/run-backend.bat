@echo off
rem 手动启动后端（也可由 Windows 计划任务调用，脱离 IDE / 终端进程树）
cd /d "%~dp0"
java -jar target\qi-0.0.1-SNAPSHOT.jar > logs\app-run.log 2>&1
