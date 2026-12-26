# Copia de la base de datos. Lo ejecuta el Programador de tareas; ver README.md
param(
    [string[]]$Destinos = @("$env:USERPROFILE\agroveterinaria\respaldos", 'D:\RespaldosAgroveterinaria'),
    [string]$Base = 'db_agroveterinaria',
    [string]$Contenedor = 'agroveterinaria-mysql',
    [int]$Dias = 60
)
$ErrorActionPreference = 'Stop'
$nombre = "agroveterinaria_$(Get-Date -Format 'yyyy-MM-dd_HHmm').sql"
$principal = $Destinos[0]
New-Item -ItemType Directory -Force $principal | Out-Null
$aviso = Join-Path $principal 'EL-ULTIMO-RESPALDO-FALLO.txt'
$temporal = Join-Path $principal "$nombre.incompleto"

try {
    $docker = "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin\docker.exe"
    if (-not (Test-Path $docker)) { $docker = 'docker' }

    # Se guarda dentro del contenedor y se copia: PowerShell 5.1 cambiaria la codificacion de las tildes
    & $docker exec $Contenedor sh -c "MYSQL_PWD=`$MYSQL_ROOT_PASSWORD mysqldump -uroot --single-transaction --result-file=/tmp/respaldo.sql $Base"
    if ($LASTEXITCODE -ne 0) { throw 'MySQL no pudo hacer la copia. Revisa que Docker Desktop este abierto.' }
    & $docker cp "${Contenedor}:/tmp/respaldo.sql" $temporal
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo sacar la copia del contenedor.' }
    if ((Get-Content $temporal -Tail 1) -notlike '*Dump completed*') { throw 'La copia salio incompleta.' }
    Move-Item $temporal (Join-Path $principal $nombre) -Force

    foreach ($otro in ($Destinos | Select-Object -Skip 1)) {
        New-Item -ItemType Directory -Force $otro | Out-Null
        Copy-Item (Join-Path $principal $nombre) $otro -Force
    }

    # Solo despues de una copia buena, y solo las que hizo este script
    foreach ($carpeta in $Destinos) {
        Get-ChildItem $carpeta -Filter 'agroveterinaria_????-??-??_????.sql' |
            Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$Dias) } | Remove-Item -Force
    }
    if (Test-Path $aviso) { Remove-Item $aviso -Force }
    "Copia lista: $nombre"
} catch {
    if (Test-Path $temporal) { Remove-Item $temporal -Force }
    "$(Get-Date -Format 'yyyy-MM-dd HH:mm')  $_" | Out-File $aviso -Encoding utf8
    Write-Output "FALLO: $_"
    exit 1
}
