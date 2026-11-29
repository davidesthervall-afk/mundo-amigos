# Administra el servidor de exaroton por su API.
#
#   servidor.ps1 Clave                    Guarda tu clave de API (se pide escrita, queda cifrada solo para tu usuario de Windows)
#   servidor.ps1 Software                 Muestra las versiones de NeoForge que ofrece exaroton
#   servidor.ps1 Crear -Software <id>     Crea el servidor en Norteamérica con esa versión de NeoForge
#   servidor.ps1 Estado                   Muestra dirección, estado, RAM y jugadores
#   servidor.ps1 Ram -Gb 6                Cambia la RAM
#   servidor.ps1 Subir                    Deja los mods y configs del servidor igual que el pack publicado
#   servidor.ps1 Encender / Apagar        Enciende o apaga el servidor
#   servidor.ps1 Comando -Texto "..."     Manda un comando a la consola (sin la barra /)
#   servidor.ps1 Log [-Lineas 40]         Muestra las últimas líneas de la consola
#   servidor.ps1 Propiedades [-Texto '{"clave":"valor"}']   Muestra o cambia server.properties
#   servidor.ps1 Listar -Ruta config      Lista una carpeta del servidor
#   servidor.ps1 Bajar -Ruta x -Local y   Descarga un archivo del servidor
#   servidor.ps1 Poner -Ruta x -Local y   Sube un archivo al servidor
#   servidor.ps1 Lista -Ruta ops [-Texto "nombre"]   Muestra o agrega a una lista (ops, whitelist)
#   servidor.ps1 Motd [-Texto "..."]     Muestra o cambia el mensaje de la lista de servidores (acepta códigos §)
#
# La clave nunca se guarda en GitHub: vive cifrada en %LOCALAPPDATA%\MundoAmigos.
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet('Clave', 'Software', 'Crear', 'Estado', 'Ram', 'Subir', 'Encender', 'Apagar', 'Comando', 'Log', 'Propiedades', 'Listar', 'Bajar', 'Poner', 'Lista', 'Motd')]
    [string]$Accion,
    [string]$Texto,
    [string]$Ruta,
    [string]$Local,
    [int]$Lineas = 40,
    [string]$Software,
    [int]$Gb = 6,
    [string]$Nombre = 'mundoamigos',
    [switch]$Forzar
)
$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$raiz = Split-Path $PSScriptRoot -Parent
$datos = Join-Path $env:LOCALAPPDATA 'MundoAmigos'
$archivoClave = Join-Path $datos 'exaroton.clave'
$archivoServidor = Join-Path $datos 'exaroton.servidor'
$api = 'https://api.exaroton.com/v1'
$packUrl = 'https://davidesthervall-afk.github.io/mundo-amigos/pack.toml'
New-Item -ItemType Directory -Force $datos | Out-Null

function Get-Clave {
    if (-not (Test-Path $archivoClave)) { throw 'Todavía no hay clave guardada. Corre: servidor.ps1 Clave' }
    $seguro = Get-Content $archivoClave | ConvertTo-SecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
function Get-Cabeza { @{ Authorization = "Bearer $(Get-Clave)"; 'User-Agent' = 'mundo-amigos-admin/1.0' } }
function Invoke-Api([string]$Metodo, [string]$Ruta, $Cuerpo) {
    $p = @{ Method = $Metodo; Uri = "$api/$Ruta"; Headers = (Get-Cabeza) }
    if ($null -ne $Cuerpo) { $p.ContentType = 'application/json'; $p.Body = [Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Compress)) }
    $r = Invoke-RestMethod @p
    if (-not $r.success) { throw "exaroton respondió con error: $($r.error)" }
    return $r.data
}
function Get-ServidorId {
    if (-not (Test-Path $archivoServidor)) { throw 'Todavía no hay servidor. Corre: servidor.ps1 Crear -Software <id>' }
    return (Get-Content $archivoServidor -Raw).Trim()
}
function ConvertTo-RutaApi([string]$ruta) { ($ruta -split '/' | ForEach-Object { [uri]::EscapeDataString($_) }) -join '/' }
function Get-Hijos([string]$id, [string]$carpeta) {
    try { $info = Invoke-Api GET "servers/$id/files/info/$(ConvertTo-RutaApi $carpeta)/" } catch { return $null }
    return @($info.children | ForEach-Object { $_ })
}
function New-Carpeta([string]$id, [string]$carpeta) {
    Invoke-RestMethod -Method PUT -Uri "$api/servers/$id/files/data/$(ConvertTo-RutaApi $carpeta)/" -Headers (Get-Cabeza) -ContentType 'inode/directory' | Out-Null
}
function Send-Archivo([string]$id, [string]$local, [string]$remoto) {
    $r = Invoke-RestMethod -Method PUT -Uri "$api/servers/$id/files/data/$(ConvertTo-RutaApi $remoto)/" -Headers (Get-Cabeza) -ContentType 'application/octet-stream' -InFile $local
    if (-not $r.success) { throw "No se pudo subir ${remoto}: $($r.error)" }
}
function Remove-Archivo([string]$id, [string]$remoto) {
    $r = Invoke-RestMethod -Method DELETE -Uri "$api/servers/$id/files/data/$(ConvertTo-RutaApi $remoto)/" -Headers (Get-Cabeza)
    if (-not $r.success) { throw "No se pudo borrar ${remoto}: $($r.error)" }
}
$estados = @{ 0 = 'apagado'; 1 = 'encendido'; 2 = 'iniciando'; 3 = 'apagándose'; 4 = 'reiniciando'; 5 = 'guardando'; 6 = 'cargando'; 7 = 'se cayó'; 8 = 'pendiente'; 10 = 'preparando' }

switch ($Accion) {
    'Clave' {
        Write-Host 'Pega tu clave de API de exaroton (no se ve mientras escribes) y presiona Enter:'
        $seguro = Read-Host -AsSecureString
        if ($seguro.Length -lt 10) { throw 'Esa clave es muy corta.' }
        $seguro | ConvertFrom-SecureString | Set-Content $archivoClave
        $cuenta = Invoke-Api GET 'account/'
        Write-Host "Clave guardada. Cuenta: $($cuenta.name) · créditos: $([math]::Round($cuenta.credits, 2))" -ForegroundColor Green
    }
    'Software' {
        $lista = @(Invoke-Api GET 'software?type=neoforge' | ForEach-Object { $_ })
        $lista | Where-Object { $_.version -match '1\.21\.1|^21\.1\.' -or $_.name -match '1\.21\.1|21\.1\.' } | ForEach-Object { '{0}  {1}  {2}' -f $_.id, $_.name, $_.version }
        if (-not $lista.Count) { Write-Host 'exaroton no devolvió versiones de NeoForge.' }
    }
    'Crear' {
        if ((Test-Path $archivoServidor) -and -not $Forzar) { throw "Ya hay un servidor guardado ($(Get-Content $archivoServidor)). Usa -Forzar para crear otro." }
        if (-not $Software) { throw 'Falta -Software <id>. Corre primero: servidor.ps1 Software' }
        $s = Invoke-Api POST 'servers/' @{ name = $Nombre; software = $Software; motd = 'Mundo Amigos'; timezone = 'America/Costa_Rica'; region = 'na' }
        Set-Content $archivoServidor $s.id
        Write-Host "Servidor creado: $($s.address) (id $($s.id))" -ForegroundColor Green
    }
    'Estado' {
        $id = Get-ServidorId
        $s = Invoke-Api GET "servers/$id"
        $ram = Invoke-Api GET "servers/$id/options/ram/"
        Write-Host "Dirección: $($s.address)"
        Write-Host "Estado:    $($estados[[int]$s.status])"
        Write-Host "Software:  $($s.software.name) $($s.software.version)"
        Write-Host "RAM:       $($ram.ram) GB"
        Write-Host "Jugadores: $($s.players.count)/$($s.players.max) $((@($s.players.list) -join ', '))"
    }
    'Encender' { $id = Get-ServidorId; Invoke-Api POST "servers/$id/start/" @{ useOwnCredits = $true } | Out-Null; Write-Host 'Encendiendo…' -ForegroundColor Green }
    'Apagar' { $id = Get-ServidorId; Invoke-Api GET "servers/$id/stop/" | Out-Null; Write-Host 'Apagando…' -ForegroundColor Green }
    'Motd' {
        $id = Get-ServidorId
        if ($Texto) { Invoke-Api POST "servers/$id/options/motd/" @{ motd = $Texto } | Out-Null }
        (Invoke-Api GET "servers/$id/options/motd/").motd
    }
    'Comando' {
        if (-not $Texto) { throw 'Falta -Texto "comando"' }
        $id = Get-ServidorId; Invoke-Api POST "servers/$id/command/" @{ command = $Texto } | Out-Null; Write-Host "Enviado: $Texto" -ForegroundColor Green
    }
    'Log' {
        $id = Get-ServidorId; $l = Invoke-Api GET "servers/$id/logs/"
        ([string]$l.content -split "`n" | Select-Object -Last $Lineas) -join "`n"
    }
    'Propiedades' {
        $id = Get-ServidorId
        if ($Texto) { Invoke-Api POST "servers/$id/files/config/server.properties/" ($Texto | ConvertFrom-Json) | Out-Null; Write-Host 'server.properties actualizado' -ForegroundColor Green }
        Invoke-Api GET "servers/$id/files/config/server.properties/" | ForEach-Object { $_ } | ForEach-Object { '{0} = {1}' -f $_.key, (@($_.value) -join ',') }
    }
    'Listar' { $id = Get-ServidorId; Get-Hijos $id $Ruta | ForEach-Object { '{0}{1}  {2}' -f $_.name, $(if ($_.isDirectory) { '/' } else { '' }), $_.size } }
    'Bajar' { $id = Get-ServidorId; Invoke-WebRequest -Uri "$api/servers/$id/files/data/$(ConvertTo-RutaApi $Ruta)/" -Headers (Get-Cabeza) -OutFile $Local -UseBasicParsing; Write-Host "Bajado: $Local" }
    'Poner' { $id = Get-ServidorId; Send-Archivo $id $Local $Ruta; Write-Host "Subido: $Ruta" -ForegroundColor Green }
    'Lista' {
        $id = Get-ServidorId
        if ($Texto) { Invoke-Api PUT "servers/$id/playerlists/$Ruta/" @{ entries = @($Texto -split ',') } | Out-Null }
        Invoke-Api GET "servers/$id/playerlists/$Ruta/" | ForEach-Object { $_ }
    }
    'Ram' {
        $id = Get-ServidorId
        $r = Invoke-Api POST "servers/$id/options/ram/" @{ ram = $Gb }
        Write-Host "RAM: $($r.ram) GB" -ForegroundColor Green
    }
    'Subir' {
        $id = Get-ServidorId
        $s = Invoke-Api GET "servers/$id"
        if (@(0, 7) -notcontains [int]$s.status -and -not $Forzar) { throw "El servidor está $($estados[[int]$s.status]). Apágalo antes de cambiar mods (o usa -Forzar)." }

        # 1. Instala el pack del lado del servidor en una carpeta local, igual que lo haría el servidor
        $local = Join-Path $datos 'servidor'
        New-Item -ItemType Directory -Force $local | Out-Null
        Copy-Item (Join-Path $raiz 'instalador\plantilla\minecraft\packwiz-installer-bootstrap.jar') $local -Force
        $java = Get-ChildItem "$env:APPDATA\PrismLauncher\java" -Recurse -Filter java.exe -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
        if (-not $java) { $java = 'java' }
        Push-Location $local
        try { & $java -jar packwiz-installer-bootstrap.jar -g -s server $packUrl | Out-Null } finally { Pop-Location }
        if ($LASTEXITCODE -ne 0) { throw 'packwiz no pudo instalar el pack del servidor.' }
        & (Join-Path $PSScriptRoot 'revisar-dependencias.ps1') -Carpeta $local -Lado server
        if ($LASTEXITCODE -ne 0) { throw 'Al pack del servidor le faltan dependencias: no se sube nada.' }

        # 2. Mods: sube los que faltan y borra los que sobran
        if ($null -eq (Get-Hijos $id 'mods')) { New-Carpeta $id 'mods' }
        $remotos = @(Get-Hijos $id 'mods' | Where-Object { -not $_.isDirectory -and $_.name -like '*.jar' })
        $locales = @(Get-ChildItem (Join-Path $local 'mods') -Filter *.jar)
        $subir = @($locales | Where-Object { $n = $_.Name; $r = $remotos | Where-Object { $_.name -eq $n }; -not $r -or [long]$r.size -ne $_.Length })
        $borrar = @($remotos | Where-Object { $locales.Name -notcontains $_.name })
        $i = 0
        foreach ($m in $subir) { $i++; Write-Host ("[{0}/{1}] subiendo {2}" -f $i, $subir.Count, $m.Name); Send-Archivo $id $m.FullName "mods/$($m.Name)" }
        foreach ($m in $borrar) { Write-Host "borrando $($m.name)"; Remove-Archivo $id "mods/$($m.name)" }

        # 3. Configs del pack (las que trae la carpeta config del pack)
        $cfg = Join-Path $local 'config'
        if (Test-Path $cfg) {
            if ($null -eq (Get-Hijos $id 'config')) { New-Carpeta $id 'config' }
            foreach ($f in Get-ChildItem $cfg -Recurse -File) {
                $rel = 'config/' + ($f.FullName.Substring($cfg.Length + 1) -replace '\\', '/')
                $padre = $rel.Substring(0, $rel.LastIndexOf('/'))
                if ($padre -ne 'config' -and $null -eq (Get-Hijos $id $padre)) { New-Carpeta $id $padre }
                Send-Archivo $id $f.FullName $rel
            }
        }
        # 4. Configs propias del servidor (carpeta servidor\ del repo, con las mismas rutas que en el servidor)
        $propias = Join-Path $raiz 'servidor'
        if (Test-Path $propias) {
            foreach ($f in Get-ChildItem $propias -Recurse -File) {
                $rel = $f.FullName.Substring($propias.Length + 1) -replace '\\', '/'
                Send-Archivo $id $f.FullName $rel
                Write-Host "config del servidor: $rel"
            }
        }
        Write-Host "Listo: $($subir.Count) mods subidos, $($borrar.Count) borrados. El servidor tiene $($locales.Count) mods." -ForegroundColor Green
    }
}
