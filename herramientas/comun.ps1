# Funciones compartidas por los scripts de la carpeta madre.
# No se ejecuta solo: lo cargan agregar-mod.ps1, quitar-mod.ps1, etc.

$ErrorActionPreference = 'Stop'
$Raiz = Split-Path $PSScriptRoot -Parent
$Packwiz = Join-Path $env:USERPROFILE 'go\bin\packwiz.exe'

# Recarga el PATH por si Git o GitHub CLI se instalaron después de abrir la terminal
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')

if (-not (Test-Path $Packwiz)) { throw "No encuentro packwiz en $Packwiz" }

# Ejecuta packwiz dentro de la carpeta madre y se detiene si falla
function Invoke-Packwiz {
    Push-Location $Raiz
    try {
        & $Packwiz @args
        if ($LASTEXITCODE -ne 0) { throw "packwiz falló (código $LASTEXITCODE)" }
    } finally {
        Pop-Location
    }
}

# Recalcula el índice, guarda el cambio en Git y lo sube a GitHub.
# Después sincroniza el servidor de exaroton si ya está configurado.
function Publish-Pack([string]$Mensaje) {
    Invoke-Packwiz refresh
    Push-Location $Raiz
    try {
        git add -A
        git diff --cached --quiet
        if ($LASTEXITCODE -eq 0) {
            Write-Host 'No hay cambios para publicar.' -ForegroundColor Yellow
            return
        }
        git commit -m $Mensaje
        if ($LASTEXITCODE -ne 0) { throw 'git commit falló' }
        git push
        if ($LASTEXITCODE -ne 0) { throw 'git push falló' }
    } finally {
        Pop-Location
    }
    Write-Host ''
    Write-Host 'Publicado en GitHub. GitHub Pages tarda alrededor de un minuto en actualizarse;' -ForegroundColor Green
    Write-Host 'después, tus amigos reciben el cambio la próxima vez que abran el juego.' -ForegroundColor Green

    $sincronizar = Join-Path $PSScriptRoot 'sincronizar-servidor.ps1'
    if (Test-Path $sincronizar) { & $sincronizar }
}
