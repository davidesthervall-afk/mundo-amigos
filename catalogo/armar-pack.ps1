# Arma pack.json (la pestaña "En el pack" del catálogo) a partir de los mods reales de la carpeta madre.
# Junta cada mod de mods/*.pw.toml con su ficha en español (fichas-pack.json) y baja ícono y capturas.
#
# Uso: armar-pack.ps1 -Salida <carpeta donde se arma el catálogo>
param([Parameter(Mandatory = $true)][string]$Salida)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$raiz = Split-Path $PSScriptRoot -Parent
$h = @{ 'User-Agent' = 'mc-pack-helper/1.0' }
$dir = Join-Path $Salida 'img\p'
New-Item -ItemType Directory -Force $dir | Out-Null

function Save-Imagen([string]$origen, [string]$destino, [int]$ancho, [string]$formato) {
    $img = [System.Drawing.Image]::FromFile($origen)
    try {
        $esc = [Math]::Min(1.0, $ancho / [double]$img.Width)
        $bmp = New-Object System.Drawing.Bitmap ([int][Math]::Max(1, $img.Width * $esc)), ([int][Math]::Max(1, $img.Height * $esc))
        $g = [System.Drawing.Graphics]::FromImage($bmp)
        $g.InterpolationMode = if ($img.Width -le 32) { 'NearestNeighbor' } else { 'HighQualityBicubic' }
        $g.DrawImage($img, 0, 0, $bmp.Width, $bmp.Height); $g.Dispose()
        if ($formato -eq 'png') { $bmp.Save($destino, [System.Drawing.Imaging.ImageFormat]::Png) }
        else {
            $codec = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
            $p = New-Object System.Drawing.Imaging.EncoderParameters 1
            $p.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter ([System.Drawing.Imaging.Encoder]::Quality), 82L
            $bmp.Save($destino, $codec, $p)
        }
        $bmp.Dispose()
    } finally { $img.Dispose() }
}
# Baja una imagen y la deja liviana. Devuelve el nombre del archivo o $null si no se pudo.
function Get-Imagen([string]$url, [string]$nombre, [bool]$esIcono) {
    $tmp = Join-Path $dir ('tmp_' + [guid]::NewGuid().ToString('N'))
    try {
        $r = Invoke-WebRequest -Uri $url -Headers $h -OutFile $tmp -PassThru -UseBasicParsing -TimeoutSec 60
        $ct = [string]$r.Headers['Content-Type']; $kb = (Get-Item $tmp).Length / 1KB
        if ($ct -match 'webp' -or $url -match '\.webp($|\?)') {
            if (-not $esIcono -and $kb -gt 450) { return $null }
            Move-Item $tmp (Join-Path $dir "$nombre.webp") -Force; return "$nombre.webp"
        }
        if ($ct -match 'gif' -or $url -match '\.gif($|\?)') {
            if ($kb -gt 2500) { return $null }
            Move-Item $tmp (Join-Path $dir "$nombre.gif") -Force; return "$nombre.gif"
        }
        if ($esIcono) { Save-Imagen $tmp (Join-Path $dir "$nombre.png") 96 'png'; return "$nombre.png" }
        Save-Imagen $tmp (Join-Path $dir "$nombre.jpg") 960 'jpg'; return "$nombre.jpg"
    } catch { return $null }
    finally { Remove-Item $tmp -Force -ErrorAction SilentlyContinue }
}

$fichas = @{}
foreach ($f in ([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'fichas-pack.json')) | ConvertFrom-Json)) { $fichas[$f.s] = $f }

$resultado = New-Object System.Collections.ArrayList
$sinFicha = @()
foreach ($t in Get-ChildItem (Join-Path $raiz 'mods') -Filter *.pw.toml) {
    $slug = $t.BaseName -replace '\.pw$', ''
    $texto = [IO.File]::ReadAllText($t.FullName)
    $ficha = $fichas[$slug]
    if (-not $ficha) { $sinFicha += $slug; continue }
    $lado = [regex]::Match($texto, 'side = "([^"]+)"').Groups[1].Value
    $mrId = [regex]::Match($texto, '(?s)\[update\.modrinth\].*?mod-id = "([^"]+)"').Groups[1].Value
    $cfId = [regex]::Match($texto, '(?s)\[update\.curseforge\].*?project-id = (\d+)').Groups[1].Value
    $nombre = [regex]::Match($texto, 'name = "([^"]+)"').Groups[1].Value
    $dl = 0; $icono = $null; $fotos = @(); $leyendas = @(); $pagina = $null
    if ($mrId) {
        $p = Invoke-RestMethod -Headers $h -Uri "https://api.modrinth.com/v2/project/$mrId"
        $nombre = $p.title; $dl = $p.downloads; $pagina = "https://modrinth.com/mod/$($p.slug)"
        if ($p.icon_url) { $icono = Get-Imagen $p.icon_url "$slug-i" $true }
        $urls = @(); $titulos = @()
        foreach ($g in (@($p.gallery) | Sort-Object { -[int]$_.featured }, ordering)) { $urls += $(if ($g.raw_url -and $g.raw_url -notmatch '\.webp$') { $g.raw_url } else { $g.url }); $titulos += [string]$g.title }
        if ($urls.Count -lt 2) {
            # Sin galería: busca capturas dentro de la descripción del mod (sin insignias ni botones)
            foreach ($m in [regex]::Matches([string]$p.body, '(?:!\[[^\]]*\]\((https?://[^)\s]+)\)|<img[^>]+src="(https?://[^"]+)")')) {
                $u = if ($m.Groups[1].Value) { $m.Groups[1].Value } else { $m.Groups[2].Value }
                if ($u -notmatch 'shields\.io|badge|kofi|ko-fi|patreon|discord|bisect|curseforge\.com/api|\.svg|banner|logo|button|support') { $urls += $u; $titulos += '' }
            }
        }
        # Las piezas no llevan capturas, los invisibles una y el resto dos: así el catálogo no pasa de 512 archivos
        $maxFotos = if ($ficha.c -eq 'piezas') { 0 } elseif ($ficha.peso -eq 'invisible') { 1 } else { 2 }
        $n = 0
        for ($k = 0; $k -lt $urls.Count -and $n -lt $maxFotos; $k++) {
            $arch = Get-Imagen $urls[$k] "$slug-$($n + 1)" $false
            if ($arch) { $fotos += "p/$arch"; $leyendas += $titulos[$k]; $n++ }
        }
    } elseif ($cfId) {
        try {
            $c = Invoke-RestMethod -Headers $h -Uri "https://api.cfwidget.com/$cfId" -TimeoutSec 30
            $nombre = $c.title; $dl = [double]$c.downloads.total; $pagina = [string]$c.urls.curseforge
            if ($c.thumbnail) { $icono = Get-Imagen $c.thumbnail "$slug-i" $true }
        } catch { Write-Host "  sin datos de CurseForge para $slug" }
    }
    [void]$resultado.Add([ordered]@{
        s = $slug; n = $nombre; c = $ficha.c; que = $ficha.que; uso = $ficha.uso; tecla = $ficha.tecla; teclaNota = $ficha.teclaNota
        cambio = $ficha.cambio; peso = $ficha.peso; para = $ficha.para; dl = $dl; lado = $lado; pagina = $pagina
        i = $(if ($icono) { "p/$icono" } else { $null }); fotos = $fotos; leyendas = $leyendas
    })
    Write-Host ("{0,-55} ícono: {1,-5} capturas: {2}" -f $slug, [bool]$icono, $fotos.Count)
}
$json = $resultado | ConvertTo-Json -Depth 4 -Compress
[IO.File]::WriteAllText((Join-Path $Salida 'pack.json'), $json, (New-Object System.Text.UTF8Encoding $false))
Write-Host "pack.json: $($resultado.Count) mods"
if ($sinFicha) { Write-Host "SIN FICHA (agrégalos a fichas-pack.json): $($sinFicha -join ', ')" -ForegroundColor Yellow }
