# conduit360 closed verification loop. v1.5
# Exit 0 = done-quality green. Anything else = not done.
# Usage: powershell -File scripts\verify-local.ps1 [-AppPort 8091] [-SkipSmoke] [-SmokeOnly]
#
# v1.1: joined multi-line captures before -match (PS returns arrays); 150s boot window.
# v1.2: health poll via curl.exe - PS 5.1 Invoke-WebRequest treats actuator's
#       application/vnd.spring-boot.actuator.v3+json as binary, so .Content is a byte
#       array and regex matching silently never succeeds. Last health response is kept
#       and included in the failure message so a red run explains itself.
#       Added -SmokeOnly to iterate on the live-smoke half without the full verify.
# v1.3: runs scripts\verify-gates.ps1 (grep gates) before the Maven build. -AppPort
#       (default 8091) boots the app with --server.port, aims every smoke request at
#       that port and sweeps orphans on that port only, so parallel worktrees can smoke
#       on offset ports without killing each other. Infra stays shared: the compose
#       project is pinned by name: conduit360 in docker-compose.local.yml.
# v1.4: the app starts with -NoNewWindow and its output goes to
#       app\target\verify-smoke-app.log. -WindowStyle Hidden used ShellExecute, which
#       hung the boot step with no child process on a non-interactive host.
# v1.5: step 2 runs mvnw clean install so the -pl app smoke boots the sibling jars
#       this run built, not stale ones from the local Maven repository.

param([int]$AppPort = 8091, [switch]$SkipSmoke, [switch]$SmokeOnly)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
$failures = @()

function Step($name, [scriptblock]$block) {
    Write-Host "==> $name"
    try {
        & $block
        Write-Host "    PASS: $name"
    } catch {
        Write-Host "    FAIL: $name - $($_.Exception.Message)"
        $script:failures += $name
    }
}

# --- 0. Grep gates (cheap, fail fast) ----------------------------------------
if (-not $SmokeOnly) {
    Step "grep gates" {
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "verify-gates.ps1")
        if ($LASTEXITCODE -ne 0) { throw "grep gates red (see VIOLATION lines above)" }
    }
}

# --- 1. Infrastructure up and genuinely ready -------------------------------
Step "compose up" {
    docker compose -f docker-compose.local.yml up -d | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "docker compose up failed" }
}

Step "postgres healthy" {
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        $state = docker inspect --format "{{.State.Health.Status}}" conduit360-postgres-1 2>$null
        if ($state -eq "healthy") { $ready = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) { throw "postgres not healthy after 60s" }
}

# --- 2. Full reactor build and test suite -----------------------------------
if (-not $SmokeOnly) {
    # install, not verify: the -pl app smoke below resolves common, daraja and testing
    # from the local Maven repository, so verify alone would boot stale sibling jars.
    Step "mvnw clean install" {
        & .\mvnw.cmd clean install
        if ($LASTEXITCODE -ne 0) { throw "reactor install failed (read the summary from the bottom)" }
    }
}

if ($SkipSmoke) {
    if ($failures.Count -eq 0) { Write-Host "VERIFY-LOCAL: GREEN (smoke skipped)"; exit 0 }
    Write-Host "VERIFY-LOCAL: RED - $($failures -join ', ')"; exit 1
}

# --- 3. Live smoke against the real server ----------------------------------
$app = $null
Step "boot app on $AppPort" {
    # clear any orphan first, give the OS a moment to release the port
    Get-NetTCPConnection -LocalPort $AppPort -State Listen -ErrorAction SilentlyContinue |
        ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Seconds 2

    # -NoNewWindow plus redirection starts via CreateProcess. -WindowStyle Hidden goes
    # through ShellExecute, which can block forever on a non-interactive host.
    $logDir = Join-Path (Get-Location) "app\target"
    New-Item -ItemType Directory -Force $logDir | Out-Null
    $script:app = Start-Process -FilePath ".\mvnw.cmd" `
        -ArgumentList "-pl", "app", "spring-boot:run", "-Dspring-boot.run.profiles=local", `
            "-Dspring-boot.run.arguments=--server.port=$AppPort" `
        -RedirectStandardOutput (Join-Path $logDir "verify-smoke-app.log") `
        -RedirectStandardError (Join-Path $logDir "verify-smoke-app.err.log") `
        -PassThru -NoNewWindow

    # 150s: run recompiles the app cold when target/ was just wiped.
    # Poll via curl.exe: PS 5.1 IWR mis-handles the actuator vnd+json content type.
    $up = $false
    $lastHealth = "(no response - connection refused)"
    for ($i = 0; $i -lt 75; $i++) {
        $out = (& curl.exe -s -m 2 http://localhost:$AppPort/actuator/health 2>$null) -join "`n"
        if ($out) { $lastHealth = $out }
        if ($out -match '"status"\s*:\s*"UP"') { $up = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $up) { throw "health never reported UP within 150s; last response: $lastHealth" }
}

Step "request id generated and echoed" {
    $r = Invoke-WebRequest -UseBasicParsing http://localhost:$AppPort/internal/ping
    if (-not $r.Headers["X-Request-Id"]) { throw "no X-Request-Id header" }
    $r2 = Invoke-WebRequest -UseBasicParsing http://localhost:$AppPort/internal/ping `
        -Headers @{ "X-Request-Id" = "verify-local-001" }
    if ($r2.Headers["X-Request-Id"] -ne "verify-local-001") { throw "request id did not round-trip" }
}

Step "http query bridge" {
    $out = (& curl.exe -s -i -X QUERY http://localhost:$AppPort/internal/ping) -join "`n"
    if ($out -notmatch "X-Original-Method: QUERY") { throw "X-Original-Method header missing" }
    if ($out -notmatch '"pong":true') { throw "pong body missing" }
}

Step "validation problem detail" {
    '{"message":""}' | Out-File -Encoding ascii -NoNewline "$env:TEMP\verify-body.json"
    $out = (& curl.exe -s -X POST http://localhost:$AppPort/internal/echo `
        -H "Content-Type: application/json" --data "@$env:TEMP\verify-body.json") -join "`n"
    Remove-Item "$env:TEMP\verify-body.json" -ErrorAction SilentlyContinue
    if ($out -notmatch '"title":"Validation failed"') { throw "validation ProblemDetail missing" }
    if ($out -notmatch '"errors"') { throw "field errors missing" }
}

Step "404 problem detail" {
    $out = (& curl.exe -s http://localhost:$AppPort/internal/does-not-exist) -join "`n"
    if ($out -notmatch '"status":404') { throw "404 ProblemDetail missing" }
    if ($out -notmatch '"requestId"') { throw "requestId missing on 404" }
}

# --- 4. Clean shutdown -------------------------------------------------------
Step "stop app" {
    Get-NetTCPConnection -LocalPort $AppPort -State Listen -ErrorAction SilentlyContinue |
        ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
    if ($script:app -and -not $script:app.HasExited) {
        Stop-Process -Id $script:app.Id -Force -ErrorAction SilentlyContinue
    }
}

if ($failures.Count -eq 0) {
    Write-Host "VERIFY-LOCAL: GREEN"
    exit 0
}
Write-Host "VERIFY-LOCAL: RED - $($failures -join ', ')"
exit 1
