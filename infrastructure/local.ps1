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
$executable = Join-Path $PSScriptRoot '..\mvnw.cmd'
if (-not (Test-Path -LiteralPath $executable)) { throw 'Maven wrapper missing' }
# Windows PowerShell can turn redirected native warnings into terminating errors.
# Check native exit codes explicitly for both commands.
$ErrorActionPreference = 'Continue'
& $executable '-Djavax.net.ssl.trustStoreType=Windows-ROOT' '-Djavax.net.ssl.trustStore=NONE' verify
if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed' }
if (-not (Get-Command docker.exe -ErrorAction SilentlyContinue)) { throw 'Install Docker Desktop' }
docker compose --profile app up -d --wait
if ($LASTEXITCODE -ne 0) { throw 'Compose startup failed' }
Write-Host 'RewardStream is ready on the configured APP_PORT (default 8080).'
