# Run from the project root. Leave existing configuration untouched.
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath .env)) {
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $config = Get-Content -LiteralPath .env.example | ForEach-Object {
            if ($_ -match '^([A-Z_]+)=CHANGE_ME.*$') {
                $bytes = New-Object byte[] 32
                $rng.GetBytes($bytes)
                $Matches[1] + '=' + [Convert]::ToBase64String($bytes)
            } else {
                $_
            }
        }
        $config | Out-File -FilePath .env -Encoding ascii -NoClobber
    } finally {
        $rng.Dispose()
    }
}
$maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($maven) {
    $executable = $maven.Source
} else {
    $executable = "$HOME\.m2\tools\apache-maven-3.9.16\bin\mvn.cmd"
    if (-not (Test-Path -LiteralPath $executable)) { throw 'Install Maven 3.9 on PATH' }
}
# Windows PowerShell can turn redirected native warnings into terminating errors.
# Check native exit codes explicitly for both commands.
$ErrorActionPreference = 'Continue'
& $executable '-Djavax.net.ssl.trustStoreType=Windows-ROOT' '-Djavax.net.ssl.trustStore=NONE' verify
if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed' }
docker compose --profile app up -d --wait
if ($LASTEXITCODE -ne 0) { throw 'Compose startup failed' }
Write-Host 'RewardStream is ready on the configured APP_PORT (default 8080).'
