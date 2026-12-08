# Arranca la app desde un jar con AOT cache (Java 25). Usuario swn / contraseña admin.
# Uso: .\run-aot.ps1            (reconstruye y reentrena solo si cambió el código)
#      .\run-aot.ps1 -Reconstruir
param([switch]$Reconstruir, [int]$Port = 8080)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$dir = 'target/aot'
$jar = 'eshop-monolith-0.1.0-SNAPSHOT.jar'
$jvm = @('-XX:TieredStopAtLevel=1')   # menos CPU al arrancar; entrenamiento y ejecución usan los mismos flags
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:SPRING_DOCKER_COMPOSE_ENABLED = 'false'
$env:PORT = "$Port"

$sources = Get-ChildItem -Recurse -File src, pom.xml | Sort-Object LastWriteTime | Select-Object -Last 1
$cache = Get-Item -LiteralPath "$dir/app.aot" -ErrorAction SilentlyContinue
if ($Reconstruir -or -not $cache -or $cache.LastWriteTime -lt $sources.LastWriteTime) {
    mvn -q -DskipTests package
    if ($LASTEXITCODE) { throw 'Falló el empaquetado (¿hay otra instancia usando el jar?)' }
    if (Test-Path -LiteralPath $dir) { Remove-Item -LiteralPath $dir -Recurse -Force }
    java '-Djarmode=tools' -jar "target/$jar" extract --destination $dir
    if ($LASTEXITCODE) { throw 'Falló la extracción del jar' }
    Push-Location $dir
    try {
        java @jvm '-XX:AOTCacheOutput=app.aot' '-Dspring.context.exit=onRefresh' -jar $jar | Out-Null
        if ($LASTEXITCODE) { throw 'Falló el entrenamiento de la caché AOT' }
    } finally { Pop-Location }
}

Set-Location $dir
java @jvm '-XX:AOTCache=app.aot' -jar $jar
