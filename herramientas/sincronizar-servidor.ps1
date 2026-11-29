# Deja el servidor de exaroton con los mismos mods que el pack publicado.
# Lo llama Publish-Pack después de cada cambio. Si el servidor está encendido, no toca nada.
$servidor = Join-Path $PSScriptRoot 'servidor.ps1'
$guardado = Join-Path $env:LOCALAPPDATA 'MundoAmigos\exaroton.servidor'
if (-not (Test-Path $guardado)) { Write-Host 'Todavía no hay servidor de exaroton configurado.' -ForegroundColor Yellow; return }
$estado = (& $servidor Estado | Out-String)
if ($estado -notmatch 'Estado:\s+apagado') {
    Write-Host 'El servidor está encendido: lo sincronizo cuando esté apagado (menú, opción 5).' -ForegroundColor Yellow
    return
}
Write-Host 'Sincronizando el servidor de exaroton…' -ForegroundColor Cyan
& $servidor Subir
