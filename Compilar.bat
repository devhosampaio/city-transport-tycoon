@echo off
setlocal
cd /d "%~dp0"
if not exist "build" mkdir "build"
javac -encoding UTF-8 -d build src\main\java\*.java
if errorlevel 1 (
    echo Falha na compilacao.
    pause
    exit /b 1
)
echo Compilacao concluida com sucesso.
pause
endlocal
