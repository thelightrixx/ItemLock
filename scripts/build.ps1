[CmdletBinding()]
param([switch]$Coverage, [switch]$Offline)
$ErrorActionPreference = 'Stop'
$ItemLockProjekt = Split-Path $PSScriptRoot -Parent
$ItemLockWerkzeuge = Join-Path $ItemLockProjekt '.tools'
$ItemLockMavenVersion = '3.9.11'
$ItemLockMaven = $env:ITEMLOCK_MVN
if (!$ItemLockMaven) {
    $ItemLockMavenBefehl = Get-Command mvn -ErrorAction SilentlyContinue
    if ($ItemLockMavenBefehl) { $ItemLockMaven = $ItemLockMavenBefehl.Source }
}
if (!$ItemLockMaven) {
    $ItemLockMaven = Join-Path $ItemLockWerkzeuge "apache-maven-$ItemLockMavenVersion\bin\mvn.cmd"
    if (!(Test-Path -LiteralPath $ItemLockMaven)) {
        if ($Offline) { throw 'Maven fehlt. Im Offline-Modus werden keine Werkzeuge heruntergeladen.' }
        New-Item -ItemType Directory -Path $ItemLockWerkzeuge -Force | Out-Null
        $ItemLockArchiv = Join-Path $ItemLockWerkzeuge "apache-maven-$ItemLockMavenVersion-bin.zip"
        Invoke-WebRequest -UseBasicParsing -Uri "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$ItemLockMavenVersion/apache-maven-$ItemLockMavenVersion-bin.zip" -OutFile $ItemLockArchiv -TimeoutSec 120
        $ItemLockSha512 = '03e2d65d4483a3396980629f260e25cac0d8b6f7f2791e4dc20bc83f9514db8d0f05b0479e699a5f34679250c49c8e52e961262ded468a20de0be254d8207076'
        if ((Get-FileHash -LiteralPath $ItemLockArchiv -Algorithm SHA512).Hash -ne $ItemLockSha512) { throw 'Die Maven-Pruefsumme stimmt nicht.' }
        Expand-Archive -LiteralPath $ItemLockArchiv -DestinationPath $ItemLockWerkzeuge -Force
    }
}
$ItemLockJava = (Get-Command java -ErrorAction Stop).Source
if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/javac.exe'))) {
    $ItemLockJava = Join-Path $env:JAVA_HOME 'bin/java.exe'
}
if (!(Test-Path -LiteralPath (Join-Path (Split-Path $ItemLockJava -Parent) 'javac.exe'))) { throw 'Ein vollständiges JDK mit javac wird benötigt.' }
$ItemLockJavaAusgabe = (& $ItemLockJava --version | Out-String)
if ($ItemLockJavaAusgabe -notmatch '(?:openjdk|java) (?<major>[0-9]+)' -or [int]$Matches.major -lt 25) { throw 'Zum Bauen wird JDK 25 oder neuer benoetigt.' }
$ItemLockVorherigesJava = $env:JAVA_HOME
$ItemLockVorherigesPythonUtf8 = $env:PYTHONUTF8
$env:JAVA_HOME = Split-Path (Split-Path $ItemLockJava -Parent) -Parent
Push-Location $ItemLockProjekt
try {
    $env:PYTHONUTF8 = '1'
    & python scripts/check-version.py
    if ($LASTEXITCODE -ne 0) { throw 'Versionspruefung fehlgeschlagen.' }
    & python scripts/check-docs.py
    if ($LASTEXITCODE -ne 0) { throw 'Dokumentationspruefung fehlgeschlagen.' }
    & python -m unittest discover -s scripts/tests -v
    if ($LASTEXITCODE -ne 0) { throw 'Skripttests fehlgeschlagen.' }
    $ItemLockArgumente = @('-B', '-ntp', 'clean', 'verify')
    if ($Coverage) { $ItemLockArgumente += '-Pcoverage' }
    if ($Offline) { $ItemLockArgumente += '-o' }
    & $ItemLockMaven @ItemLockArgumente
    if ($LASTEXITCODE -ne 0) { throw 'Maven-Verifizierung fehlgeschlagen.' }
    & python scripts/prepare-release.py
    if ($LASTEXITCODE -ne 0) { throw 'JAR-Pruefung fehlgeschlagen.' }
    Write-Host 'Gepruefte JARs, Quellen und SHA256SUMS.txt liegen unter dist/.'
} finally {
    Pop-Location
    $env:JAVA_HOME = $ItemLockVorherigesJava
    $env:PYTHONUTF8 = $ItemLockVorherigesPythonUtf8
}
