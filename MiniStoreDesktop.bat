@echo off
rem Inicia MiniStore Desktop. Sirve en la carpeta del zip y en la del proyecto.
rem Usa el primer Java 17 o superior que encuentre: carpeta jre, JAVA_HOME o PATH.
setlocal EnableExtensions DisableDelayedExpansion
title MiniStore Desktop

rem La aplicacion busca res y data en la carpeta actual
cd /d "%~dp0"
if errorlevel 1 goto sin_carpeta

set "APP_JAR=MinistoreDesktop.jar"
if not exist "%APP_JAR%" set "APP_JAR=target\MinistoreDesktop.jar"
if not exist "%APP_JAR%" goto incompleta
if not exist "res\app.properties" goto incompleta

rem Los datos y el registro se guardan en esta carpeta
(echo.) 2>nul >"arranque.log"
if errorlevel 1 goto sin_escritura
if not exist "arranque.log" goto sin_escritura

set "JAVA_DIR="
set "JAVA_VISTO="
call :probar "%~dp0jre\bin\"
if not defined JAVA_DIR if defined JAVA_HOME call :probar "%JAVA_HOME:"=%\bin\"
if not defined JAVA_DIR for /f "delims=" %%J in ('where java.exe 2^>nul') do if not defined JAVA_DIR call :probar "%%~dpJ"
if not defined JAVA_DIR goto sin_java

rem javaw no deja abierta la ventana negra; lo que imprima queda en arranque.log
start "" /b "%JAVA_DIR%javaw.exe" -splash:res/splash.gif -jar "%APP_JAR%" >"arranque.log" 2>&1
if errorlevel 1 goto no_inicio
exit /b 0

rem Deja la carpeta en JAVA_DIR si contiene un Java 17 o superior
:probar
if not exist "%~1java.exe" exit /b
if not exist "%~1javaw.exe" exit /b
set "VER="
rem Se entra a la carpeta porque una ruta con parentesis rompe el for
pushd "%~1"
for /f "tokens=3" %%V in ('.\java.exe -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.specification.version ="') do set "VER=%%V"
popd
if not defined VER exit /b
set "JAVA_VISTO=%VER%"
rem Java 8 y anteriores se identifican como 1.8
for /f "delims=." %%V in ("%VER%") do if %%V GEQ 17 set "JAVA_DIR=%~1"
exit /b

:sin_java
echo.
if defined JAVA_VISTO echo Se encontro Java %JAVA_VISTO%, pero MiniStore necesita Java 17 o superior.
if not defined JAVA_VISTO echo No se encontro Java. MiniStore necesita Java 17 o superior.
echo Descarguelo de https://adoptium.net, instalelo y vuelva a intentar.
goto error

:incompleta
echo.
echo Faltan archivos de la aplicacion.
echo Descomprima el zip completo y ejecute este archivo desde esa carpeta.
echo En el proyecto, compile primero con: mvn package
goto error

:sin_escritura
echo.
echo No se puede escribir en esta carpeta:
echo   "%CD%"
echo Mueva la aplicacion a otra, por ejemplo Documentos.
goto error

:sin_carpeta
echo.
echo No se pudo abrir la carpeta de la aplicacion. Copiela a un disco de este equipo.
goto error

:no_inicio
echo.
echo No se pudo iniciar Java. Revise arranque.log.

:error
echo.
pause
exit /b 1
