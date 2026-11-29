# Pregenera el mundo del servidor con Chunky.
# Si el autoapagado de exaroton lo apaga a mitad de camino, lo vuelve a encender y sigue donde iba.
#   pregenerar.ps1 [-Radio 3000] [-Continuar]
param([int]$Radio = 3000, [switch]$Continuar)
$ErrorActionPreference = 'Stop'
$s = Join-Path $PSScriptRoot 'servidor.ps1'
$pages = 'https://davidesthervall-afk.github.io/mundo-amigos/index.toml'

# 1. Espera a que GitHub Pages publique Chunky y lo sube al servidor
$limite = (Get-Date).AddMinutes(10)
function Get-Indice { $r = Invoke-WebRequest $pages -UseBasicParsing -Headers @{ 'Cache-Control' = 'no-cache' }; if ($r.Content -is [byte[]]) { [Text.Encoding]::UTF8.GetString($r.Content) } else { [string]$r.Content } }
while ((Get-Indice) -notmatch 'chunky') {
    if ((Get-Date) -gt $limite) { throw 'GitHub Pages todavía no tiene Chunky.' }
    Start-Sleep -Seconds 15
}
if ((& $s Estado | Out-String) -match 'Estado:\s+apagado') { & $s Subir | Select-String 'subiendo|Listo' | ForEach-Object { $_.Line } }

# 2. Enciende, arranca la tarea y la retoma cada vez que el servidor se apaga
$primera = -not $Continuar
$fin = (Get-Date).AddHours(5)
while ((Get-Date) -lt $fin) {
    if ((& $s Estado | Out-String) -match 'Estado:\s+apagado') {
        & $s Encender | Out-Null
        $espera = (Get-Date).AddMinutes(6)
        while ((& $s Estado | Out-String) -notmatch 'Estado:\s+encendido') { if ((Get-Date) -gt $espera) { throw 'El servidor no terminó de encender.' }; Start-Sleep -Seconds 15 }
        Start-Sleep -Seconds 20
        if ($primera) {
            foreach ($c in 'gamerule doInsomnia false', 'chunky spawn', "chunky radius $Radio", 'chunky start') { & $s Comando -Texto $c | Out-Null; Start-Sleep -Seconds 2 }
            $primera = $false
        } else { & $s Comando -Texto 'chunky continue' | Out-Null }
        Write-Host "$(Get-Date -Format HH:mm) servidor encendido, Chunky trabajando"
    }
    $log = (& $s Log -Lineas 80 | Out-String)
    if ($log -match 'Task finished') {
        Write-Host "$(Get-Date -Format HH:mm) Pregeneración terminada" -ForegroundColor Green
        & $s Apagar | Out-Null
        return
    }
    $avance = ([regex]::Matches($log, '\[Chunky\][^\r\n]*?\d+\.\d+%') | Select-Object -Last 1).Value
    if ($avance) { Write-Host "$(Get-Date -Format HH:mm) $avance" }
    Start-Sleep -Seconds 120
}
Write-Host 'Se acabó el tiempo de espera; corre pregenerar.ps1 -Continuar para seguir.' -ForegroundColor Yellow
