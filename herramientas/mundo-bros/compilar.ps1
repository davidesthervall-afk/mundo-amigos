# Compila el mod Mundo Bros (guía de Modonomicon, tecla H, botones y bienvenida).
#   compilar.ps1  ->  arte + guía regenerados, archivos\mundo-bros-<versión>.jar y mods\mundo-bros.pw.toml
$ErrorActionPreference = 'Stop'
$raiz = Split-Path (Split-Path $PSScriptRoot)
$lib = Join-Path $env:APPDATA 'PrismLauncher\libraries'
$jdk = Join-Path $env:APPDATA 'PrismLauncher\java\java-runtime-delta\bin'
$src = Join-Path $PSScriptRoot 'src'
$cache = Join-Path $env:LOCALAPPDATA 'MundoAmigos\mundo-bros-cache'
New-Item -ItemType Directory -Force $cache | Out-Null
$version = ([regex]::Match((Get-Content "$src\META-INF\neoforge.mods.toml" -Raw), '(?m)^version\s*=\s*"([^"]+)"')).Groups[1].Value

# Modonomicon (para compilar y para sus texturas base)
$modoToml = Get-Content (Join-Path $raiz 'mods\modonomicon.pw.toml') -Raw
$modoUrl = ([regex]::Match($modoToml, 'url = "([^"]+)"')).Groups[1].Value
$modoJar = Join-Path $cache ([IO.Path]::GetFileName([uri]::UnescapeDataString($modoUrl)))
if (-not (Test-Path $modoJar)) { Invoke-WebRequest $modoUrl -OutFile $modoJar -UseBasicParsing -Headers @{ 'User-Agent' = 'mundo-amigos-admin/1.0' } }
$modoTex = Join-Path $cache 'modonomicon-textures'
if (-not (Test-Path $modoTex)) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $z = [IO.Compression.ZipFile]::OpenRead($modoJar)
    foreach ($e in $z.Entries | Where-Object { $_.FullName -like 'assets/modonomicon/textures/*' -and $_.Length -gt 0 }) {
        $d = Join-Path $modoTex ($e.FullName.Substring('assets/modonomicon/textures/'.Length)); New-Item -ItemType Directory -Force (Split-Path $d) | Out-Null
        [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $d, $true)
    }
    $z.Dispose()
}

# Corpse y Curios (solo para compilar el botón "Transferir objetos" del cuerpo)
function Get-JarDelPack($nombre) {
    $url = ([regex]::Match((Get-Content (Join-Path $raiz "mods\$nombre.pw.toml") -Raw), 'url = "([^"]+)"')).Groups[1].Value
    $dest = Join-Path $cache ([IO.Path]::GetFileName([uri]::UnescapeDataString($url)))
    if (-not (Test-Path $dest)) { Invoke-WebRequest $url -OutFile $dest -UseBasicParsing -Headers @{ 'User-Agent' = 'mundo-amigos-admin/1.0' } }
    $dest
}
$corpseJar = Get-JarDelPack 'corpse'
$curiosJar = Get-JarDelPack 'curios'

# 1. Arte y guía
& "$jdk\java.exe" "$PSScriptRoot\arte\Arte.java" "$src\assets\mundobros\textures" $modoTex
if ($LASTEXITCODE -ne 0) { throw 'Falló el arte' }
$gson = (Get-ChildItem $lib -Recurse -Filter 'gson-2.10.1.jar' | Select-Object -First 1).FullName
& "$jdk\java.exe" -cp $gson "$PSScriptRoot\guia\Guia.java" $raiz $src "$PSScriptRoot\items.txt"
if ($LASTEXITCODE -ne 0) { throw 'Falló la guía' }

# 2. Código
$cp = @(
    "$lib\net\neoforged\neoforge\21.1.268\neoforge-21.1.268-client.jar"
    "$lib\net\minecraft\client\1.21.1-20240808.144430\client-1.21.1-20240808.144430-srg.jar"
    "$lib\net\neoforged\neoforge\21.1.268\neoforge-21.1.268-universal.jar"
    "$lib\net\neoforged\fancymodloader\loader\4.0.45\loader-4.0.45.jar"
    "$lib\net\neoforged\bus\8.0.5\bus-8.0.5.jar"
    "$lib\net\neoforged\mergetool\2.0.0\mergetool-2.0.0-api.jar"
    $modoJar
    $corpseJar
    $curiosJar
    "$lib\net\fabricmc\sponge-mixin\0.16.4+mixin.0.8.7\sponge-mixin-0.16.4+mixin.0.8.7.jar"
) + @(Get-ChildItem $lib -Recurse -Filter *.jar | Where-Object { $_.Name -match '^(netty-buffer|netty-common|netty-transport|netty-codec|joml|lwjgl-3|lwjgl-glfw|lwjgl-opengl|slf4j-api|logging|datafixerupper|brigadier|guava-3|fastutil|gson-2.10|jsr305|annotations|authlib)' -and $_.Name -notmatch 'natives' } | ForEach-Object FullName)
$tmp = Join-Path $env:TEMP 'mundo-bros-build'
Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force "$tmp\clases" | Out-Null
$fuentes = @(Get-ChildItem $src -Recurse -Filter *.java | ForEach-Object FullName)
& "$jdk\javac.exe" --release 21 -proc:none -nowarn -encoding UTF-8 -cp ($cp -join ';') -d "$tmp\clases" $fuentes
if ($LASTEXITCODE -ne 0) { throw 'No compiló' }
foreach ($d in 'META-INF', 'assets', 'data', 'resourcepacks') { Copy-Item "$src\$d" "$tmp\clases\$d" -Recurse }
Copy-Item "$src\mundobros.mixins.json" "$tmp\clases\"

# 3. Jar y ficha de packwiz (va en el juego de todos y en el servidor)
$destino = Join-Path $raiz 'archivos'
New-Item -ItemType Directory -Force $destino | Out-Null
Get-ChildItem $destino -Filter 'mundo-bros-*.jar' | Remove-Item
$jar = Join-Path $destino "mundo-bros-$version.jar"
& "$jdk\jar.exe" --create --file $jar -C "$tmp\clases" .
if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el jar' }
$hash = (Get-FileHash $jar -Algorithm SHA256).Hash.ToLower()
$toml = "name = `"Mundo Bros`"`nfilename = `"mundo-bros-$version.jar`"`nside = `"both`"`n`n[download]`nurl = `"https://davidesthervall-afk.github.io/mundo-amigos/archivos/mundo-bros-$version.jar`"`nhash-format = `"sha256`"`nhash = `"$hash`"`n"
[IO.File]::WriteAllText((Join-Path $raiz 'mods\mundo-bros.pw.toml'), $toml, (New-Object Text.UTF8Encoding $false))
Write-Host "Listo: $jar" -ForegroundColor Green