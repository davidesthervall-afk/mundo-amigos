# Deja el servidor de exaroton con los mismos mods que el pack publicado.
# Lo llama Publish-Pack después de cada cambio. Si el servidor está encendido, no toca nada.
$servidor = Join-Path $PSScriptRoot 'servidor.ps1'
$guardado = Join-Path $env:LOCALAPPDATA 'MundoAmigos\exaroton.servidor'
if (-not (Test-Path $guardado)) { Write-Host 'Todavía no hay servidor de exaroton configurado.' -ForegroundColor Yellow; return }
# Estado escribe con Write-Host: 6>&1 lo convierte en texto que se puede revisar
$estado = (& $servidor Estado 6>&1 | Out-String)
if ($estado -notmatch 'Estado:\s+(apagado|se cay)') {
    Write-Host 'El servidor está encendido: lo sincronizo cuando esté apagado (menú, opción 5).' -ForegroundColor Yellow
    return
}

# Subir instala el pack desde GitHub Pages: espera a que Pages tenga la misma lista de mods que la carpeta
$local = (Get-Content (Join-Path (Split-Path $PSScriptRoot) 'index.toml') -Raw) -replace "`r", ''
$limite = (Get-Date).AddMinutes(5)
while ($true) {
    try {
        $r = Invoke-WebRequest 'https://davidesthervall-afk.github.io/mundo-amigos/index.toml' -UseBasicParsing -Headers @{ 'Cache-Control' = 'no-cache' }
        $remoto = if ($r.Content -is [byte[]]) { [Text.Encoding]::UTF8.GetString($r.Content) } else { [string]$r.Content }
        if (($remoto -replace "`r", '') -eq $local) { break }
    } catch {}
    if ((Get-Date) -gt $limite) { Write-Host 'GitHub Pages todavía no se actualiza; usa la opción 5 del menú en un rato.' -ForegroundColor Yellow; return }
    Write-Host 'Esperando a que GitHub Pages publique el cambio…' -ForegroundColor DarkGray
    Start-Sleep -Seconds 20
}
Write-Host 'Sincronizando el servidor de exaroton…' -ForegroundColor Cyan
& $servidor Subir
