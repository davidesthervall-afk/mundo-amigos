# Completa la lista de "Explorar": nombre, descargas, ícono y una captura de cada mod (desde Modrinth).
# Uso: armar-explorar.ps1 -Base explorar-base.json -Salida <carpeta del sitio>
param([Parameter(Mandatory = $true)][string]$Base, [Parameter(Mandatory = $true)][string]$Salida)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$h = @{ 'User-Agent' = 'mc-pack-helper/1.0' }
$dirIco = Join-Path $Salida 'img\e'; $dirFoto = Join-Path $Salida 'img\f'
New-Item -ItemType Directory -Force $dirIco, $dirFoto | Out-Null

function Save-Png([string]$origen, [string]$destino, [int]$lado) {
    $img = [System.Drawing.Image]::FromFile($origen)
    try {
        $bmp = New-Object System.Drawing.Bitmap $lado, $lado
        $g = [System.Drawing.Graphics]::FromImage($bmp)
        $g.InterpolationMode = if ($img.Width -le 32) { 'NearestNeighbor' } else { 'HighQualityBicubic' }
        $g.DrawImage($img, 0, 0, $lado, $lado); $g.Dispose()
        $bmp.Save($destino, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
    } finally { $img.Dispose() }
}
function Save-Jpg([string]$origen, [string]$destino, [int]$ancho) {
    $img = [System.Drawing.Image]::FromFile($origen)
    try {
        $esc = [Math]::Min(1.0, $ancho / [double]$img.Width)
        $bmp = New-Object System.Drawing.Bitmap ([int]($img.Width * $esc)), ([int]($img.Height * $esc))
        $g = [System.Drawing.Graphics]::FromImage($bmp); $g.InterpolationMode = 'HighQualityBicubic'
        $g.DrawImage($img, 0, 0, $bmp.Width, $bmp.Height); $g.Dispose()
        $codec = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
        $p = New-Object System.Drawing.Imaging.EncoderParameters 1
        $p.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter ([System.Drawing.Imaging.Encoder]::Quality), 80L
        $bmp.Save($destino, $codec, $p); $bmp.Dispose()
    } finally { $img.Dispose() }
}
function Get-Archivo([string]$url, [string]$dir, [string]$nombre, [string]$tipo) {
    $tmp = Join-Path $dir ('tmp_' + [guid]::NewGuid().ToString('N'))
    $r = Invoke-WebRequest -Uri $url -Headers $h -OutFile $tmp -PassThru -UseBasicParsing
    $ct = [string]$r.Headers['Content-Type']; $kb = (Get-Item $tmp).Length / 1KB
    try {
        if ($ct -match 'webp|gif' -or $url -match '\.(webp|gif)($|\?)') {
            $ext = if ($ct -match 'gif' -or $url -match '\.gif') { '.gif' } else { '.webp' }
            if ($tipo -eq 'foto' -and $kb -gt 400) { return $null }
            Move-Item $tmp (Join-Path $dir "$nombre$ext") -Force; return "$nombre$ext"
        }
        if ($tipo -eq 'icono') {
            if ($kb -le 30) { Move-Item $tmp (Join-Path $dir "$nombre.png") -Force } else { Save-Png $tmp (Join-Path $dir "$nombre.png") 96; Remove-Item $tmp -Force }
            return "$nombre.png"
        }
        Save-Jpg $tmp (Join-Path $dir "$nombre.jpg") 520; Remove-Item $tmp -Force; return "$nombre.jpg"
    } catch { Remove-Item $tmp -Force -ErrorAction SilentlyContinue; return $null }
}

$lista = [IO.File]::ReadAllText((Resolve-Path $Base)) | ConvertFrom-Json
$proyectos = @{}
for ($i = 0; $i -lt $lista.Count; $i += 60) {
    $lote = $lista[$i..([Math]::Min($i + 59, $lista.Count - 1))].s
    $ids = ($lote | ForEach-Object { '"' + $_ + '"' }) -join ','
    foreach ($p in (Invoke-RestMethod -Headers $h -Uri ("https://api.modrinth.com/v2/projects?ids=[" + $ids + "]"))) { $proyectos[$p.slug] = $p }
}
$salidaLista = New-Object System.Collections.ArrayList
$faltan = @()
foreach ($m in $lista) {
    $p = $proyectos[$m.s]
    if (-not $p -or $p.loaders -notcontains 'neoforge' -or $p.game_versions -notcontains '1.21.1') { $faltan += $m.s; continue }
    $ico = $null; if ($p.icon_url) { $ico = Get-Archivo $p.icon_url $dirIco $m.s 'icono' }
    $foto = $null
    $gal = @($p.gallery) | Sort-Object { -[int]$_.featured }, ordering | Select-Object -First 1
    if ($gal) { $foto = Get-Archivo $gal.url $dirFoto $m.s 'foto' }
    [void]$salidaLista.Add([ordered]@{ s = $m.s; n = $p.title; d = $m.d; c = $m.c; cam = $m.cam; p = $m.p; r = $m.r; dl = $p.downloads; i = $(if ($ico) { "e/$ico" } else { $null }); f = $(if ($foto) { "f/$foto" } else { $null }) })
}
$json = ($salidaLista | ConvertTo-Json -Depth 3 -Compress)
[IO.File]::WriteAllText((Join-Path $Salida 'explorar.json'), $json, (New-Object System.Text.UTF8Encoding $false))
Write-Host "Mods en la lista: $($salidaLista.Count)"
Write-Host "Con captura: $(@($salidaLista | Where-Object { $_.f }).Count) | con ícono: $(@($salidaLista | Where-Object { $_.i }).Count)"
if ($faltan) { Write-Host "Descartados (no existen o no son para NeoForge 1.21.1): $($faltan -join ', ')" }
