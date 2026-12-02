$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not (Test-Path "out")) {
    New-Item -ItemType Directory -Path "out" | Out-Null
}

$sources = Get-ChildItem -Path "src" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName
Write-Host "Compilando proyecto con javac (Java 17)..." -ForegroundColor Cyan
& javac -encoding UTF-8 -d "out" -p "lib\postgresql-42.7.13.jar" $sources
if ($LASTEXITCODE -ne 0) {
    throw "Error al compilar el proyecto."
}

Write-Host "Iniciando MainDaemon..." -ForegroundColor Green
& java -p "out;lib\postgresql-42.7.13.jar" -m INF513_Proyecto1_Grupo03CC/sockets.MainDaemon @args
