# Busca teclas repetidas en tu juego (las que se usan jugando, no las de JEI ni las del mouse).
# Uso: revisar-teclas.ps1 [-Arreglar]
#   -Arreglar deja sin tecla los atajos de "abrir configuración/opciones" que chocan con otra cosa.
#   El juego tiene que estar cerrado para arreglar.
param([switch]$Arreglar)
$opciones = Join-Path $env:APPDATA 'PrismLauncher\instances\MundoAmigos\minecraft\options.txt'
$teclas = Get-Content $opciones | Where-Object { $_ -match '^key_' } | ForEach-Object {
    $k, $v = $_ -split ':', 2
    [pscustomobject]@{ Accion = $k.Substring(4); Tecla = $v }
}
$choques = @($teclas | Where-Object { $_.Tecla -notmatch 'unknown|mouse' -and $_.Accion -notmatch '^key\.jei\.' } |
    Group-Object Tecla | Where-Object Count -gt 1)
if (-not $choques) { Write-Host 'No hay teclas repetidas.' -ForegroundColor Green; return }
foreach ($c in $choques) { Write-Host ("{0,-28} {1}" -f $c.Name, (($c.Group.Accion) -join ', ')) }

if ($Arreglar) {
    $texto = [IO.File]::ReadAllText($opciones)
    $sueltas = foreach ($c in $choques) { $c.Group.Accion | Where-Object { $_ -match 'config|options|settings|menu' } }
    foreach ($a in $sueltas) {
        $texto = [regex]::Replace($texto, "(?m)^key_$([regex]::Escape($a)):[^\r\n]*", "key_${a}:key.keyboard.unknown")
        Write-Host "Sin tecla: $a" -ForegroundColor Green
    }
    [IO.File]::WriteAllText($opciones, $texto, (New-Object Text.UTF8Encoding $false))
    if (-not $sueltas) { Write-Host 'Ninguno es de configuración: esos choques hay que decidirlos a mano en Opciones > Controles.' -ForegroundColor Yellow }
}
