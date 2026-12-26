@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo ERRO: JDK nao encontrado. Instale o Java JDK 21 ou superior.
    echo O comando javac precisa estar disponivel no PATH.
    pause
    exit /b 1
)

if not exist "build" mkdir "build"
echo Compilando Linha Propria...
javac -encoding UTF-8 -d build src\main\java\*.java
if errorlevel 1 (
    echo.
    echo Falha na compilacao. Nenhuma versao antiga sera executada.
    pause
    exit /b 1
)

echo.
echo Iniciando Linha Propria...
java -cp build Main
endlocal
