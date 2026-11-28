param(
    [Parameter(Mandatory = $true)][string]$ServerDirectory,
    [ValidateSet('base', 'radars', 'arcon', 'full')][string[]]$Profiles = @('base', 'radars', 'arcon', 'full'),
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path $PSScriptRoot -Parent
Push-Location $projectDirectory
try {
    $serverPath = (Resolve-Path -LiteralPath $ServerDirectory).Path
    $properties = Get-Content -LiteralPath (Join-Path $serverPath 'server.properties')
    $levelEntry = $properties | Where-Object { $_ -match '^level-name=' } | Select-Object -First 1
    $levelName = if ($levelEntry) { $levelEntry.Substring(11) } else { 'world' }
    if (!(Test-Path -LiteralPath (Join-Path $serverPath "$levelName/level.dat"))) {
        throw 'Use an existing server world. This check never creates a test world.'
    }
    $logDirectory = Join-Path $projectDirectory 'build/integration-checks'
    New-Item -ItemType Directory -Force -Path $logDirectory | Out-Null
    foreach ($profile in $Profiles) {
        $log = Join-Path $logDirectory "$profile.log"
        $arguments = @('runServer', '--console=plain', '--no-daemon',
            '-I', 'dev/assembly-checks/checks.init.gradle',
            "-PintegrationProfile=$profile", "-PrunDirectory=$serverPath")
        if ($Offline) { $arguments += '--offline' }
        # Native stderr warnings must be captured, not mistaken for a failed process by PowerShell 5.
        $ErrorActionPreference = 'Continue'
        & ./gradlew.bat @arguments > $log 2>&1
        $exitCode = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
        $result = Get-Content -LiteralPath $log -Raw
        if ($exitCode -ne 0 -or $result -notmatch 'CBCAT ASSEMBLY AUDIT PASSED:' -or $result -notmatch 'BUILD SUCCESSFUL') {
            throw "Integration profile $profile failed; inspect $log"
        }
        Write-Host "PASS: $profile ($log)"
    }
} finally {
    Pop-Location
}
