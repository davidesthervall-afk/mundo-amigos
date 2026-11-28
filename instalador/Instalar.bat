@echo off
setlocal
title Instalador de Mundo Amigos
echo.
echo  ==========================================
echo    Instalador de Mundo Amigos (Minecraft)
echo  ==========================================
echo.
echo  [1/2] Instalando Prism Launcher...
winget install --id PrismLauncher.PrismLauncher --exact --accept-package-agreements --accept-source-agreements
set "PRISM=%LOCALAPPDATA%\Programs\PrismLauncher\prismlauncher.exe"
if not exist "%PRISM%" set "PRISM=%ProgramFiles%\PrismLauncher\prismlauncher.exe"
if not exist "%PRISM%" goto :manual
echo.
echo  [2/2] Agregando la instancia "Mundo Amigos" a Prism Launcher...
start "" "%PRISM%" --import "https://davidesthervall-afk.github.io/mundo-amigos/instalador/MundoAmigos.zip"
echo.
echo  Listo. En la ventana de Prism Launcher:
echo    1. Inicia sesion con tu cuenta de Microsoft (boton de cuentas, arriba a la derecha).
echo    2. Selecciona "Mundo Amigos" y dale a "Iniciar".
echo  Los mods se instalan y actualizan solos cada vez que abres el juego.
echo.
pause
exit /b 0

:manual
echo.
echo  No se pudo instalar Prism Launcher automaticamente.
echo  1. Descargalo de https://prismlauncher.org e instalalo.
echo  2. Descarga https://davidesthervall-afk.github.io/mundo-amigos/instalador/MundoAmigos.zip
echo  3. Arrastra MundoAmigos.zip a la ventana de Prism Launcher.
echo.
pause
exit /b 1
