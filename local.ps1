param(
    [ValidateSet('up', 'down', 'ps', 'logs', 'check', 'mail-check')]
    [string]$Action = 'up',
    [string]$Service
)

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$compose = @('compose', '-f', 'docker-compose.yml', '-f', 'compose.local.yaml')

if ($Action -eq 'up' -and !(Test-Path -LiteralPath .env)) {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $secret = [Convert]::ToBase64String($bytes)
    (Get-Content .env.example) -replace '^JWT_SECRET=$', "JWT_SECRET=$secret" |
        Set-Content -Encoding ascii .env
    Write-Host 'Created local .env with a random JWT secret.'
}

switch ($Action) {
    'up' {
        docker @compose up -d --build --wait --wait-timeout 360
        if ($LASTEXITCODE -ne 0) { throw 'Startup failed. Check local.ps1 ps and local.ps1 logs.' }
        for ($attempt = 1; $attempt -le 15; $attempt++) {
            try {
                $movies = Invoke-RestMethod 'http://localhost:5173/api/v1/movies' -TimeoutSec 8
                if (!$movies) { throw 'Waiting for movie data' }
                break
            } catch {
                if ($attempt -eq 15) { throw }
                Start-Sleep -Seconds 3
            }
        }
        Write-Host 'Open http://localhost:5173'
    }
    'logs' {
        $services = @()
        if ($Service) { $services += $Service }
        docker @compose logs --tail 100 -f @services
    }
    'mail-check' {
        # Use the same SMTP settings as the app without consuming any Kafka events.
        $output = docker @compose run --rm --no-deps -T `
            -e SPRING_MAIL_TEST_CONNECTION=true `
            -e SPRING_KAFKA_LISTENER_AUTO_STARTUP=false `
            -e SPRING_MAIN_WEB_APPLICATION_TYPE=none notification-service
        $result = $LASTEXITCODE
        if ($output -match 'AuthenticationFailedException|535-5.7.8') {
            Write-Host 'Gmail rejected sign-in. Check MAIL_USERNAME and generate a fresh MAIL_PASSWORD for the same account in .env.'
            exit 1
        }
        if ($result -ne 0 -or !($output -match 'Notification delivery mode: SMTP')) {
            Write-Host 'SMTP check failed. Check both mail fields in .env, the notification image and network access to smtp.gmail.com:587.'
            exit 1
        }
        Write-Host 'Gmail SMTP authentication succeeded. No email was sent.'
    }
    'check' {
        docker @compose config --quiet
        if ($LASTEXITCODE -ne 0) { throw 'Invalid Compose configuration' }
        $base = 'http://localhost:5173/api/v1'
        $movies = Invoke-RestMethod "$base/movies"
        if (!$movies) { throw 'No sample movies found' }
        $shows = Invoke-RestMethod "$base/movies/$($movies[0].id)/shows"
        if (!$shows) { throw 'No shows found for first movie' }
        $seats = Invoke-RestMethod "$base/seats/show/$($shows[0].showId)"
        if (!$seats) { throw 'No seats found' }
        Write-Host "OK - $($movies.Count) movies, $($shows.Count) shows for the first movie, $($seats.Count) seats for its first show."
    }
    default { docker @compose $Action }
}
exit $LASTEXITCODE
