@echo off
setlocal
title Instalador de Mundo Bros
echo.
echo  ==========================================
echo    Instalador de Mundo Bros (Minecraft)
echo  ==========================================
echo.
echo  [1/2] Instalando Prism Launcher...
winget install --id PrismLauncher.PrismLauncher --exact --accept-package-agreements --accept-source-agreements
set "PRISM=%LOCALAPPDATA%\Programs\PrismLauncher\prismlauncher.exe"
if not exist "%PRISM%" set "PRISM=%ProgramFiles%\PrismLauncher\prismlauncher.exe"
if not exist "%PRISM%" goto :manual
echo.
echo  [2/2] Agregando la instancia "Mundo Bros" a Prism Launcher...
start "" "%PRISM%" --import "https://davidesthervall-afk.github.io/mundo-amigos/instalador/Mundo%%20Bros.zip"
echo.
echo  En la ventana de Prism Launcher:
echo    1. Si pregunta, dale OK para importar "Mundo Bros".
echo    2. Arriba a la derecha: Cuentas ^> Administrar cuentas ^> Agregar Microsoft.
echo    3. Selecciona "Mundo Bros" y dale a "Iniciar".
echo  La primera vez descarga todo (unos minutos). Despues se actualiza solo.
echo  En el juego, entra con el boton "Entrar a Mundo Bros".
echo.
pause
exit /b 0

:manual
echo.
echo  No se pudo instalar Prism Launcher automaticamente.
echo  1. Descargalo de https://prismlauncher.org e instalalo.
echo  2. Descarga https://davidesthervall-afk.github.io/mundo-amigos/instalador/Mundo%%20Bros.zip
echo  3. Arrastra Mundo Bros.zip a la ventana de Prism Launcher.
echo.
pause
exit /b 1
