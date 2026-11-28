# Agrega un mod a la carpeta madre y lo publica.
#
# Ejemplos:
#   .\agregar-mod.ps1 create
#   .\agregar-mod.ps1 https://modrinth.com/mod/farmers-delight
#   .\agregar-mod.ps1 jei -Fuente curseforge
#
# Acepta el nombre del mod, su "slug" o el enlace de Modrinth o CurseForge.
# Si el mod necesita otros mods (dependencias), packwiz pregunta si agregarlos: responde Y.

param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Mod,

    [ValidateSet('modrinth', 'curseforge')]
    [string]$Fuente = 'modrinth'
)

. (Join-Path $PSScriptRoot 'comun.ps1')

if ($Mod -match 'curseforge\.com') { $Fuente = 'curseforge' }

Invoke-Packwiz $Fuente add $Mod
Publish-Pack "Agregar mod: $Mod"
