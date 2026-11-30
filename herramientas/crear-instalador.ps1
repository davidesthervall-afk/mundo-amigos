# Genera los dos archivos que reciben tus amigos, dentro de la carpeta "instalador":
#   - MundoAmigos.zip: instancia de Prism Launcher que sincroniza los mods antes de abrir el juego
#   - Instalar.bat:    instala Prism Launcher e importa esa instancia con doble clic
#
# Solo hace falta volver a ejecutarlo si cambia la dirección de GitHub Pages
# o la plantilla (memoria RAM, versión de NeoForge de la instancia, etc.).
# Agregar o quitar mods NO requiere regenerar el instalador.

$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
$config = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot 'config.json')) | ConvertFrom-Json
$plantilla = Join-Path $raiz 'instalador\plantilla'
$zip = Join-Path $raiz 'instalador\Mundo Bros.zip'
$bat = Join-Path $raiz 'instalador\Instalar.bat'
$utf8 = New-Object System.Text.UTF8Encoding $false

# --- MundoAmigos.zip -------------------------------------------------------
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
if (Test-Path $zip) { Remove-Item $zip -Force }
$archivo = [System.IO.Compression.ZipFile]::Open($zip, 'Create')
try {
    Get-ChildItem $plantilla -Recurse -File | ForEach-Object {
        # Las rutas dentro del zip usan "/" para que Prism las lea bien
        $relativa = $_.FullName.Substring($plantilla.Length + 1).Replace('\', '/')
        $entrada = $archivo.CreateEntry($relativa)
        $destino = $entrada.Open()
        try {
            if ($_.Name -eq 'instance.cfg') {
                $texto = [System.IO.File]::ReadAllText($_.FullName).Replace('__PACK_URL__', $config.packUrl)
                $bytes = $utf8.GetBytes($texto)
                $destino.Write($bytes, 0, $bytes.Length)
            } else {
                $origen = [System.IO.File]::OpenRead($_.FullName)
                try { $origen.CopyTo($destino) } finally { $origen.Dispose() }
            }
        } finally {
            $destino.Dispose()
        }
    }
} finally {
    $archivo.Dispose()
}

# --- Instalar.bat ----------------------------------------------------------
$lineas = @(
    '@echo off'
    'setlocal'
    'title Instalador de Mundo Bros'
    'echo.'
    'echo  =========================================='
    'echo    Instalador de Mundo Bros (Minecraft)'
    'echo  =========================================='
    'echo.'
    'echo  [1/2] Instalando Prism Launcher...'
    'winget install --id PrismLauncher.PrismLauncher --exact --accept-package-agreements --accept-source-agreements'
    'set "PRISM=%LOCALAPPDATA%\Programs\PrismLauncher\prismlauncher.exe"'
    'if not exist "%PRISM%" set "PRISM=%ProgramFiles%\PrismLauncher\prismlauncher.exe"'
    'if not exist "%PRISM%" goto :manual'
    'echo.'
    'echo  [2/2] Agregando la instancia "Mundo Bros" a Prism Launcher...'
    ('start "" "%PRISM%" --import "' + $config.zipUrl.Replace('%', '%%') + '"')
    'echo.'
    'echo  En la ventana de Prism Launcher:'
    'echo    1. Si pregunta, dale OK para importar "Mundo Bros".'
    'echo    2. Arriba a la derecha: Cuentas ^> Administrar cuentas ^> Agregar Microsoft.'
    'echo    3. Selecciona "Mundo Bros" y dale a "Iniciar".'
    'echo  La primera vez descarga todo (unos minutos). Despues se actualiza solo.'
    'echo  En el juego, entra con el boton "Entrar a Mundo Bros".'
    'echo.'
    'pause'
    'exit /b 0'
    ''
    ':manual'
    'echo.'
    'echo  No se pudo instalar Prism Launcher automaticamente.'
    'echo  1. Descargalo de https://prismlauncher.org e instalalo.'
    ('echo  2. Descarga ' + $config.zipUrl.Replace('%', '%%'))
    'echo  3. Arrastra Mundo Bros.zip a la ventana de Prism Launcher.'
    'echo.'
    'pause'
    'exit /b 1'
)
# Los .bat necesitan saltos de línea CRLF y texto ASCII
[System.IO.File]::WriteAllText($bat, (($lineas -join "`r`n") + "`r`n"), [System.Text.Encoding]::ASCII)

Write-Host "Creado: $zip"
Write-Host "Creado: $bat"
Write-Host "Instancia apunta a: $($config.packUrl)"
