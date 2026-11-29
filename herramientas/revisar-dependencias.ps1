# Revisa que a ningún mod le falte otro mod que necesita.
# Lee el archivo mods.toml de adentro de cada jar, porque Modrinth a veces no declara todas las dependencias.
#
# Uso: revisar-dependencias.ps1 -Carpeta <carpeta con una subcarpeta mods> [-Lado client|server]
param(
    [Parameter(Mandatory = $true)][string]$Carpeta,
    [ValidateSet('client', 'server')][string]$Lado = 'client'
)
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Read-Toml($zip, $name) {
    $e = $zip.GetEntry($name)
    if (-not $e) { return $null }
    $r = New-Object IO.StreamReader($e.Open())
    try { return $r.ReadToEnd() } finally { $r.Dispose() }
}

$provee = New-Object 'System.Collections.Generic.HashSet[string]'
foreach ($x in 'minecraft', 'neoforge', 'java', 'forge') { [void]$provee.Add($x) }
$pedidos = @()
$deForge = @()

foreach ($j in Get-ChildItem (Join-Path $Carpeta 'mods') -Filter *.jar) {
    $z = [IO.Compression.ZipFile]::OpenRead($j.FullName)
    try {
        $tomls = @('META-INF/neoforge.mods.toml', 'META-INF/mods.toml') | ForEach-Object { Read-Toml $z $_ } | Where-Object { $_ }
        # NeoForge 1.21.1 solo lee neoforge.mods.toml: un jar que solo trae mods.toml es de Forge y no carga
        if (-not $z.GetEntry('META-INF/neoforge.mods.toml') -and $z.GetEntry('META-INF/mods.toml')) { $deForge += $j.Name }
        # Mods que vienen metidos dentro de otro jar
        foreach ($e in $z.Entries | Where-Object { $_.FullName -match '^META-INF/(jarjar|jars)/.+\.jar$' }) {
            $ms = New-Object IO.MemoryStream
            $s = $e.Open(); $s.CopyTo($ms); $s.Dispose(); $ms.Position = 0
            try {
                $z2 = New-Object IO.Compression.ZipArchive($ms)
                foreach ($n in 'META-INF/neoforge.mods.toml', 'META-INF/mods.toml') {
                    $t2 = Read-Toml $z2 $n
                    if ($t2) { foreach ($m in [regex]::Matches($t2, '(?m)^\s*modId\s*=\s*"([^"]+)"')) { [void]$provee.Add($m.Groups[1].Value) } }
                }
                $z2.Dispose()
            } catch {}
        }
    } finally { $z.Dispose() }

    foreach ($t in $tomls) {
        foreach ($b in [regex]::Split($t, '(?m)^\s*\[\[')) {
            if ($b -match '^mods\]\]') {
                $id = [regex]::Match($b, 'modId\s*=\s*"([^"]+)"').Groups[1].Value
                if ($id) { [void]$provee.Add($id) }
            } elseif ($b -match '^dependencies\.([^\]]+)\]\]') {
                $de = $Matches[1].Trim('"')
                $id = [regex]::Match($b, 'modId\s*=\s*"([^"]+)"').Groups[1].Value
                $tipo = [regex]::Match($b, '(?i)type\s*=\s*"([^"]+)"').Groups[1].Value
                $obligatorio = [regex]::Match($b, '(?i)mandatory\s*=\s*(true|false)').Groups[1].Value
                $lad = [regex]::Match($b, '(?i)side\s*=\s*"([^"]+)"').Groups[1].Value
                $requerido = $tipo -eq 'required' -or ($tipo -eq '' -and $obligatorio -eq 'true')
                if ($requerido -and -not ($Lado -eq 'server' -and $lad -eq 'CLIENT')) {
                    $pedidos += [pscustomobject]@{ Mod = $de; Necesita = $id; Jar = $j.Name }
                }
            }
        }
    }
}

if ($deForge.Count) {
    Write-Host "Estos jars son de Forge, no de NeoForge (busca la versión NeoForge en Modrinth):" -ForegroundColor Red
    $deForge | ForEach-Object { Write-Host "  $_" }
    exit 1
}
$faltan = @($pedidos | Where-Object { -not $provee.Contains($_.Necesita) })
if ($faltan.Count) {
    Write-Host "Faltan dependencias ($Lado):" -ForegroundColor Yellow
    $faltan | ForEach-Object { Write-Host "  $($_.Mod) ($($_.Jar)) necesita $($_.Necesita)" }
    exit 1
}
Write-Host "No falta ninguna dependencia ($Lado)." -ForegroundColor Green
