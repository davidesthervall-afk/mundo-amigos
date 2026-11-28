@echo off
rem Abre el menu para agregar, quitar y actualizar mods de la carpeta madre.
rem -ExecutionPolicy Bypass aplica solo a esta ventana: no cambia la configuracion de Windows.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0herramientas\menu.ps1"
