# Busca versiones nuevas de todos los mods (para Minecraft 1.21.1) y publica las actualizaciones.
# packwiz muestra la lista de cambios y pregunta antes de aplicarlos.

. (Join-Path $PSScriptRoot 'comun.ps1')

Invoke-Packwiz update --all
Publish-Pack 'Actualizar mods'
