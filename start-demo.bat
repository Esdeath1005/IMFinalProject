@echo off
rem SportMap one-click demo launcher: runs start-demo.ps1 (see that file for details)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-demo.ps1" %*
