# Quita un mod de la carpeta madre y publica el cambio.
# En las PCs de tus amigos se borra solo la próxima vez que abran el juego.
#
# Ejemplo:
#   .\quitar-mod.ps1 create
#
# El nombre es el del archivo en la carpeta mods, sin ".pw.toml".

param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Mod
)

. (Join-Path $PSScriptRoot 'comun.ps1')

Invoke-Packwiz remove $Mod
Publish-Pack "Quitar mod: $Mod"
