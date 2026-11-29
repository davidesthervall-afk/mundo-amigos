# Agrega al pack todo lo que pongas en la carpeta "buzon":
#   - archivos .jar de mods (los busca en Modrinth por su huella digital)
#   - un archivo lista.txt con un mod por línea: enlace de Modrinth o CurseForge, o el nombre del mod
#
# Después prueba la instalación del cliente y del servidor, revisa que no falte ninguna pieza
# (y agrega solas las que falten), escribe una ficha básica para el catálogo, publica el pack
# y sincroniza el servidor de exaroton.
param([switch]$SinPublicar)

. (Join-Path $PSScriptRoot 'comun.ps1')
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$h = @{ 'User-Agent' = 'mundo-amigos-admin/1.0' }
$buzon = Join-Path $Raiz 'buzon'
$hechos = Join-Path $buzon 'procesados'
New-Item -ItemType Directory -Force $hechos | Out-Null

$antes = @(Get-ChildItem (Join-Path $Raiz 'mods') -Filter *.pw.toml | ForEach-Object Name)
$noEncontrados = @()

# 1. Jars sueltos
foreach ($jar in Get-ChildItem $buzon -Filter *.jar -File) {
    $sha1 = (Get-FileHash $jar.FullName -Algorithm SHA1).Hash.ToLower()
    try {
        $v = Invoke-RestMethod -Headers $h -Uri "https://api.modrinth.com/v2/version_file/${sha1}?algorithm=sha1"
        Write-Host "Agregando $($jar.Name) (Modrinth)" -ForegroundColor Cyan
        Invoke-Packwiz -y modrinth add --project-id $v.project_id --version-id $v.id
        Move-Item $jar.FullName (Join-Path $hechos $jar.Name) -Force
    } catch {
        Write-Host "No encontré $($jar.Name) en Modrinth. Pon su enlace de CurseForge en lista.txt." -ForegroundColor Yellow
        $noEncontrados += $jar.Name
    }
}

# 2. lista.txt
$lista = Join-Path $buzon 'lista.txt'
if (Test-Path $lista) {
    $pendientes = @()
    foreach ($l in Get-Content $lista) {
        $l = $l.Trim()
        if (-not $l -or $l.StartsWith('#')) { continue }
        try {
            Write-Host "Agregando $l" -ForegroundColor Cyan
            if ($l -match 'curseforge\.com/minecraft/[^/]+/([^/?#]+)') {
                # CurseForge mezcla archivos de Forge y NeoForge; primero se prueba el mismo mod en Modrinth
                $slug = $Matches[1]
                try { Invoke-Packwiz -y modrinth add $slug; Write-Host "  (usé la versión de Modrinth)" -ForegroundColor DarkGray }
                catch { Invoke-Packwiz -y curseforge add $l }
            } else { Invoke-Packwiz -y modrinth add $l }
        } catch {
            Write-Host "  No se pudo agregar: $l" -ForegroundColor Yellow
            $pendientes += $l; $noEncontrados += $l
        }
    }
    Move-Item $lista (Join-Path $hechos ("lista-{0:yyyy-MM-dd-HHmm}.txt" -f (Get-Date))) -Force
    if ($pendientes) { Set-Content $lista (@('# No se pudieron agregar (revisa el enlace):') + $pendientes) }
}

$nuevos = @(Get-ChildItem (Join-Path $Raiz 'mods') -Filter *.pw.toml | Where-Object { $antes -notcontains $_.Name })
if (-not $nuevos) { Write-Host 'No había nada nuevo en el buzón.' -ForegroundColor Yellow; return }

# 3. Prueba de instalación y piezas que falten
function Test-Pack {
    Invoke-Packwiz refresh | Out-Null
    $java = Get-ChildItem "$env:APPDATA\PrismLauncher\java" -Recurse -Filter java.exe -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    $srv = Start-Process -FilePath $Packwiz -ArgumentList 'serve', '--port', '8089' -WorkingDirectory $Raiz -PassThru -WindowStyle Hidden
    Start-Sleep -Seconds 3
    $faltan = @()
    try {
        foreach ($lado in 'client', 'server') {
            $d = Join-Path $env:LOCALAPPDATA "MundoAmigos\prueba-$lado"
            New-Item -ItemType Directory -Force $d | Out-Null
            Copy-Item (Join-Path $Raiz 'instalador\plantilla\minecraft\packwiz-installer-bootstrap.jar') $d -Force
            Push-Location $d
            try { & $java -jar packwiz-installer-bootstrap.jar -g -s $lado http://localhost:8089/pack.toml | Out-Null } finally { Pop-Location }
            $salida = & (Join-Path $PSScriptRoot 'revisar-dependencias.ps1') -Carpeta $d -Lado $lado 6>&1 | Out-String
            if ($salida -match 'son de Forge') {
                $jars = [regex]::Matches($salida, '(?m)^\s+(\S+\.jar)\s*$') | ForEach-Object { $_.Groups[1].Value }
                throw "Estos mods son de Forge y no cargan en NeoForge: $($jars -join ', '). No se publicó nada; quítalos o pon el enlace de Modrinth."
            }
            $faltan += [regex]::Matches($salida, 'necesita (\S+)') | ForEach-Object { $_.Groups[1].Value }
        }
    } finally { Stop-Process -Id $srv.Id -Force -ErrorAction SilentlyContinue }
    return @($faltan | Sort-Object -Unique)
}
$faltan = Test-Pack
if ($faltan) {
    foreach ($f in $faltan) {
        Write-Host "Falta la pieza '$f': la busco en Modrinth" -ForegroundColor Cyan
        $ok = $false
        foreach ($intento in @($f, ($f -replace '_', '-'))) { try { Invoke-Packwiz -y modrinth add $intento | Out-Host; $ok = $true; break } catch {} }
        if (-not $ok) { Write-Host "  No la encontré sola: $f" -ForegroundColor Yellow }
    }
    $faltan = Test-Pack
    if ($faltan) { throw "Todavía faltan piezas: $($faltan -join ', '). No se publicó nada; pásale esta lista a Claude." }
    $nuevos = @(Get-ChildItem (Join-Path $Raiz 'mods') -Filter *.pw.toml | Where-Object { $antes -notcontains $_.Name })
}

# 4. Ficha básica para el catálogo (Claude puede traducirla después)
$rutaFichas = Join-Path $Raiz 'catalogo\fichas-pack.json'
$fichas = @([IO.File]::ReadAllText($rutaFichas) | ConvertFrom-Json | ForEach-Object { $_ })
$categorias = @{ library = 'piezas'; optimization = 'invisibles'; decoration = 'visual'; storage = 'inventario'; transportation = 'moverse'; worldgen = 'explorar'; adventure = 'explorar'; food = 'granja'; equipment = 'herramientas'; utility = 'herramientas' }
foreach ($n in $nuevos) {
    $slug = $n.BaseName -replace '\.pw$', ''
    if ($fichas.s -contains $slug) { continue }
    $texto = [IO.File]::ReadAllText($n.FullName)
    $mrId = [regex]::Match($texto, '(?s)\[update\.modrinth\].*?mod-id = "([^"]+)"').Groups[1].Value
    $c = 'herramientas'; $que = [regex]::Match($texto, 'name = "([^"]+)"').Groups[1].Value
    if ($mrId) {
        $p = Invoke-RestMethod -Headers $h -Uri "https://api.modrinth.com/v2/project/$mrId"
        $que = $p.description
        foreach ($cat in @($p.categories)) { if ($categorias.ContainsKey($cat)) { $c = $categorias[$cat]; break } }
    }
    $uso = $null; if ($c -ne 'piezas') { $uso = [object[]]@($que) }
    $fichas += [pscustomobject]@{ s = $slug; c = $c; que = $que; uso = $uso; para = $null; tecla = $null; cambio = 1; peso = $(if ($c -in 'piezas', 'invisibles') { 'invisible' } else { 'ligero' }); nueva = $true }
}
$json = "[`n" + (($fichas | ForEach-Object { $_ | ConvertTo-Json -Compress -Depth 4 }) -join ",`n") + "`n]`n"
[IO.File]::WriteAllText($rutaFichas, $json, (New-Object Text.UTF8Encoding $false))

$nombres = ($nuevos | ForEach-Object { $_.BaseName -replace '\.pw$', '' }) -join ', '
Write-Host ''
Write-Host "Agregados: $nombres" -ForegroundColor Green
if ($noEncontrados) { Write-Host "Sin agregar: $($noEncontrados -join ', ')" -ForegroundColor Yellow }
Write-Host 'Abre el juego una vez para confirmar que arranca, y revisa las teclas con la opción del menú.'
if (-not $SinPublicar) { Publish-Pack "Agregar mods del buzón: $nombres" }
