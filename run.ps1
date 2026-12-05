param([switch]$BuildOnly)

$ErrorActionPreference = 'Stop'
$source = Join-Path $PSScriptRoot 'src'
$output = Join-Path $PSScriptRoot 'build'
$driver = Join-Path $PSScriptRoot 'lib/mysql-connector-j-8.2.0.jar'
if (-not (Test-Path -LiteralPath $driver)) { throw "JDBC driver missing: $driver" }

$compiler = 'javac'
$runtime = 'java'
if ($env:JAVA_HOME) {
    $compiler = Join-Path $env:JAVA_HOME 'bin/javac.exe'
    $runtime = Join-Path $env:JAVA_HOME 'bin/java.exe'
}
New-Item -ItemType Directory -Force -Path $output | Out-Null
$javaSources = @(Get-ChildItem -LiteralPath $source -Recurse -Filter '*.java' | ForEach-Object FullName)
& $compiler -encoding UTF-8 -d $output @javaSources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($BuildOnly) { Write-Host 'Build OK'; exit 0 }

[Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
if (-not [Console]::IsOutputRedirected -and [Console]::WindowWidth -gt 0) {
    $env:COLUMNS = [Console]::WindowWidth
}
$terminalOptions = @()
if (-not [Console]::IsOutputRedirected -and $Host.UI.SupportsVirtualTerminal) {
    $terminalOptions += '-Dshop.wheel.ansi=true'
}
& $runtime @terminalOptions '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp "$output;$driver" shop.app.Main
exit $LASTEXITCODE
