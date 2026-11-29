# Compila el mod Alerta Roja con las librerías que Prism ya descargó y lo deja listo para el pack.
#   compilar.ps1   ->  archivos\alerta-roja-<versión>.jar  y  mods\alerta-roja.pw.toml
$ErrorActionPreference = 'Stop'
$raiz = Split-Path (Split-Path $PSScriptRoot)
$lib = Join-Path $env:APPDATA 'PrismLauncher\libraries'
$jdk = Join-Path $env:APPDATA 'PrismLauncher\java\java-runtime-delta\bin'
$version = ([regex]::Match((Get-Content "$PSScriptRoot\src\META-INF\neoforge.mods.toml" -Raw), 'version\s*=\s*"([^"]+)"')).Groups[1].Value

$cp = @(
    "$lib\net\minecraft\client\1.21.1-20240808.144430\client-1.21.1-20240808.144430-srg.jar"
    "$lib\net\neoforged\neoforge\21.1.268\neoforge-21.1.268-universal.jar"
    "$lib\net\neoforged\fancymodloader\loader\4.0.45\loader-4.0.45.jar"
    "$lib\net\neoforged\bus\8.0.5\bus-8.0.5.jar"
    "$lib\net\neoforged\mergetool\2.0.0\mergetool-2.0.0-api.jar"
) + @(Get-ChildItem $lib -Recurse -Filter *.jar | Where-Object { $_.Name -match '^(joml|lwjgl-3|lwjgl-opengl|slf4j-api|logging|datafixerupper|brigadier|guava-3|fastutil|gson-2.10|jsr305|annotations)' -and $_.Name -notmatch 'natives' } | ForEach-Object FullName)

$tmp = Join-Path $env:TEMP 'alerta-roja-build'
Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force "$tmp\clases" | Out-Null
$fuentes = @(Get-ChildItem "$PSScriptRoot\src" -Recurse -Filter *.java | ForEach-Object FullName)
& "$jdk\javac.exe" --release 21 -nowarn -encoding UTF-8 -cp ($cp -join ';') -d "$tmp\clases" $fuentes
if ($LASTEXITCODE -ne 0) { throw 'No compiló' }
Copy-Item "$PSScriptRoot\src\META-INF" "$tmp\clases\META-INF" -Recurse

$destino = Join-Path $raiz 'archivos'
New-Item -ItemType Directory -Force $destino | Out-Null
$jar = Join-Path $destino "alerta-roja-$version.jar"
Remove-Item $jar -ErrorAction SilentlyContinue
& "$jdk\jar.exe" --create --file $jar -C "$tmp\clases" .
if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el jar' }

# Ficha de packwiz: se descarga desde GitHub Pages y va solo en el juego de los amigos
$hash = (Get-FileHash $jar -Algorithm SHA256).Hash.ToLower()
$toml = @"
name = "Alerta Roja"
filename = "alerta-roja-$version.jar"
side = "client"

[download]
url = "https://davidesthervall-afk.github.io/mundo-amigos/archivos/alerta-roja-$version.jar"
hash-format = "sha256"
hash = "$hash"
"@
[IO.File]::WriteAllText((Join-Path $raiz 'mods\alerta-roja.pw.toml'), $toml.Replace("`r`n", "`n") + "`n", (New-Object Text.UTF8Encoding $false))
Write-Host "Listo: $jar" -ForegroundColor Green
