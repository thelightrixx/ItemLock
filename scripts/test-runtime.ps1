[CmdletBinding()]
param([ValidateSet('1.21', '26', '26.3')][string[]]$Variants = @('1.21', '26', '26.3'))
$ErrorActionPreference = 'Stop'
$ItemLockProjekt = Split-Path $PSScriptRoot -Parent
$ItemLockWerkzeuge = [IO.Path]::GetFullPath((Join-Path $ItemLockProjekt '.tools'))
$ItemLockVersion = ([xml](Get-Content -LiteralPath (Join-Path $ItemLockProjekt 'pom.xml') -Raw)).project.version
$ItemLockJava = (Get-Command java -ErrorAction Stop).Source
$ItemLockJavaOrdner = Split-Path $ItemLockJava -Parent
$ItemLockProbeOrdner = Join-Path $ItemLockWerkzeuge 'runtime-probe-build'
$ItemLockKlassen = Join-Path $ItemLockProbeOrdner 'classes'
New-Item -ItemType Directory -Path $ItemLockKlassen -Force | Out-Null
$ItemLockServerOrdner = @{}

foreach ($ItemLockVariante in $Variants) {
    $ItemLockName = if ($ItemLockVariante -eq '26.3') { 'runtime-26.3' } elseif ($ItemLockVariante -eq '26') { 'runtime-26' } else { 'runtime-1.21' }
    $ItemLockServer = [IO.Path]::GetFullPath((Join-Path $ItemLockWerkzeuge $ItemLockName))
    if (!$ItemLockServer.StartsWith($ItemLockWerkzeuge + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw 'Testserver liegt außerhalb von .tools/.' }
    if ((Get-Item -LiteralPath $ItemLockServer).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Testserver darf kein Verzeichnislink sein.' }
    foreach ($ItemLockPfad in @('paper.jar', 'eula.txt', 'server.properties')) {
        if (!(Test-Path -LiteralPath (Join-Path $ItemLockServer $ItemLockPfad))) { throw "Vorbereiteter Testserver fehlt: $ItemLockServer/$ItemLockPfad" }
    }
    if ((Get-Content -LiteralPath (Join-Path $ItemLockServer 'eula.txt') -Raw) -notmatch '(?m)^eula=true\s*$') { throw 'Die EULA muss für diesen Testserver bereits akzeptiert sein.' }
    if ((Get-Content -LiteralPath (Join-Path $ItemLockServer 'server.properties') -Raw) -notmatch '(?m)^server-ip=127\.0\.0\.1\s*$') { throw 'Testserver muss ausdrücklich an 127.0.0.1 gebunden sein.' }
    $ItemLockServerOrdner[$ItemLockVariante] = $ItemLockServer
}

$ItemLockApi = Join-Path $env:USERPROFILE '.m2/repository/io/papermc/paper/paper-api/1.21.1-R0.1-SNAPSHOT/paper-api-1.21.1-R0.1-SNAPSHOT.jar'
if (!(Test-Path -LiteralPath $ItemLockApi)) { throw 'Paper-1.21-API im lokalen Maven-Repository fehlt; zuerst bauen.' }
$ItemLockPlugin = Join-Path $ItemLockProjekt "dist/ItemLock-$ItemLockVersion-paper-1.21.jar"
$ItemLockBibliotheken = @($ItemLockApi, $ItemLockPlugin)
foreach ($ItemLockServer in $ItemLockServerOrdner.Values) {
    $ItemLockBibliotheken += @(Get-ChildItem -LiteralPath (Join-Path $ItemLockServer 'libraries') -Recurse -File -Filter *.jar | Sort-Object FullName | ForEach-Object { $_.FullName })
}
$ItemLockQuelle = Join-Path $PSScriptRoot 'runtime-probe/src/de/lightrixx/itemlock/probe/LaufzeitProbe.java'
$ItemLockArgumente = @('--release', '21', '-encoding', 'UTF-8', '-cp', ('"' + (($ItemLockBibliotheken | Select-Object -Unique) -join ';').Replace('\', '/') + '"'), '-d', ('"' + $ItemLockKlassen.Replace('\', '/') + '"'), ('"' + $ItemLockQuelle.Replace('\', '/') + '"'))
$ItemLockArgumentDatei = Join-Path $ItemLockProbeOrdner 'javac.args'
[IO.File]::WriteAllLines($ItemLockArgumentDatei, $ItemLockArgumente, [Text.UTF8Encoding]::new($false))
& (Join-Path $ItemLockJavaOrdner 'javac.exe') ('@' + $ItemLockArgumentDatei)
if ($LASTEXITCODE -ne 0) { throw 'Laufzeitprobe konnte nicht kompiliert werden.' }
$ItemLockMetadaten = "name: ItemLockProbe`nversion: $ItemLockVersion`nmain: de.lightrixx.itemlock.probe.LaufzeitProbe`napi-version: '1.21'`ndepend: [ItemLock]`n"
[IO.File]::WriteAllText((Join-Path $ItemLockKlassen 'plugin.yml'), $ItemLockMetadaten, [Text.UTF8Encoding]::new($false))
$ItemLockProbeJar = Join-Path $ItemLockProbeOrdner 'ItemLockProbe.jar'
& (Join-Path $ItemLockJavaOrdner 'jar.exe') --create --file $ItemLockProbeJar -C $ItemLockKlassen .
if ($LASTEXITCODE -ne 0) { throw 'Laufzeitprobe konnte nicht gepackt werden.' }

foreach ($ItemLockVariante in $Variants) {
    $ItemLockServer = $ItemLockServerOrdner[$ItemLockVariante]
    $ItemLockSuffix = if ($ItemLockVariante -eq '1.21') { 'paper-1.21' } else { 'paper' }
    $ItemLockJar = Join-Path $ItemLockProjekt "dist/ItemLock-$ItemLockVersion-$ItemLockSuffix.jar"
    Copy-Item -LiteralPath $ItemLockJar -Destination (Join-Path $ItemLockServer 'plugins/ItemLock.jar')
    Copy-Item -LiteralPath $ItemLockProbeJar -Destination (Join-Path $ItemLockServer 'plugins/ItemLockProbe.jar')
    $ItemLockHash = (Get-FileHash -LiteralPath $ItemLockJar -Algorithm SHA256).Hash.ToLowerInvariant()
    foreach ($ItemLockMarker in @('runtime-first.json', 'runtime-restart.json')) {
        $ItemLockMarkerPfad = Join-Path $ItemLockServer $ItemLockMarker
        if (Test-Path -LiteralPath $ItemLockMarkerPfad) {
            Move-Item -LiteralPath $ItemLockMarkerPfad -Destination ($ItemLockMarkerPfad + '.before-' + [Guid]::NewGuid().ToString('N'))
        }
    }
    foreach ($ItemLockPhase in @('first', 'restart')) {
        $ItemLockLog = Join-Path $ItemLockServer "quality-$ItemLockVersion-$ItemLockPhase.log"
        $ItemLockFehlerLog = Join-Path $ItemLockServer "quality-$ItemLockVersion-$ItemLockPhase.err.log"
        Write-Host "Pruefe Paper $ItemLockVariante ($ItemLockPhase) mit $ItemLockVersion ..."
        $ItemLockProzess = Start-Process -FilePath $ItemLockJava -ArgumentList @('-Dfile.encoding=UTF-8', '-XX:ActiveProcessorCount=2', '-Xms256M', '-Xmx768M', '-jar', 'paper.jar', '--nogui') -WorkingDirectory $ItemLockServer -WindowStyle Hidden -RedirectStandardOutput $ItemLockLog -RedirectStandardError $ItemLockFehlerLog -PassThru
        $ItemLockFrist = [DateTime]::UtcNow.AddMinutes(3)
        try {
            while (!$ItemLockProzess.WaitForExit(1000)) {
                if ([DateTime]::UtcNow -gt $ItemLockFrist) { throw "Testserver-Zeitueberschreitung: $ItemLockLog" }
            }
        } finally {
            if (!$ItemLockProzess.HasExited) { Stop-Process -Id $ItemLockProzess.Id -Force }
        }
        $ItemLockBericht = Get-Content -LiteralPath (Join-Path $ItemLockServer "runtime-$ItemLockPhase.json") -Raw | ConvertFrom-Json
        if ($ItemLockBericht.sha256 -ne $ItemLockHash -or $ItemLockBericht.version -ne $ItemLockVersion -or (Get-Content -LiteralPath $ItemLockLog -Raw) -notmatch "ITEMLOCK_LAUFZEIT_OK $ItemLockPhase") { throw "Laufzeitprobe fehlgeschlagen: $ItemLockLog" }
        Write-Host "Paper $($ItemLockBericht.paper): $($ItemLockBericht.checks) Laufzeitpruefungen erfolgreich ($ItemLockPhase)."
    }
}
