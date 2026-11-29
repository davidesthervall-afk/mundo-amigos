# Menú para administrar los mods de la carpeta madre.
# Se abre con doble clic en "Administrar mods.bat".

. (Join-Path $PSScriptRoot 'comun.ps1')
$ErrorActionPreference = 'Continue'

function Show-Menu {
    Clear-Host
    Write-Host ''
    Write-Host '  ==========================================' -ForegroundColor Cyan
    Write-Host '    Mundo Amigos - Administrar mods' -ForegroundColor Cyan
    Write-Host '  ==========================================' -ForegroundColor Cyan
    Write-Host ''
    Write-Host '   1) Agregar un mod'
    Write-Host '   2) Quitar un mod'
    Write-Host '   3) Ver la lista de mods'
    Write-Host '   4) Actualizar todos los mods'
    Write-Host '   5) Sincronizar el servidor de exaroton'
    Write-Host '   6) Agregar lo que está en la carpeta buzon'
    Write-Host '   7) Revisar teclas repetidas (y arreglar las de configuración)'
    Write-Host '   8) Ver el estado del servidor'
    Write-Host '   0) Salir'
    Write-Host ''
}

while ($true) {
    Show-Menu
    $opcion = Read-Host '  Elige una opción'
    Write-Host ''
    try {
        switch ($opcion) {
            '1' {
                $mod = Read-Host '  Nombre o enlace del mod (Modrinth o CurseForge)'
                if ($mod) { & (Join-Path $PSScriptRoot 'agregar-mod.ps1') $mod }
            }
            '2' {
                Invoke-Packwiz list
                Write-Host ''
                $mod = Read-Host '  Nombre del mod a quitar (tal como aparece en la carpeta mods, sin .pw.toml)'
                if ($mod) { & (Join-Path $PSScriptRoot 'quitar-mod.ps1') $mod }
            }
            '3' { Invoke-Packwiz list }
            '4' { & (Join-Path $PSScriptRoot 'actualizar-mods.ps1') }
            '5' {
                $sincronizar = Join-Path $PSScriptRoot 'sincronizar-servidor.ps1'
                if (Test-Path $sincronizar) { & $sincronizar }
                else { Write-Host '  La sincronización con exaroton todavía no está configurada.' -ForegroundColor Yellow }
            }
            '6' { & (Join-Path $PSScriptRoot 'procesar-buzon.ps1') }
            '7' { & (Join-Path $PSScriptRoot 'revisar-teclas.ps1') -Arreglar }
            '8' { & (Join-Path $PSScriptRoot 'servidor.ps1') Estado }
            '0' { return }
            default { Write-Host '  Opción no válida.' -ForegroundColor Yellow }
        }
    } catch {
        Write-Host ''
        Write-Host "  Error: $($_.Exception.Message)" -ForegroundColor Red
    }
    Write-Host ''
    Read-Host '  Presiona Enter para volver al menú' | Out-Null
}
