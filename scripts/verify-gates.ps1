# conduit360 grep gates. v1.0
# Exit 0 = every gate green. Anything else = a law is broken.
# Usage: powershell -File scripts\verify-gates.ps1     (Windows PowerShell 5.1)
#        pwsh -File scripts/verify-gates.ps1           (PowerShell 7, CI on Linux)
#
# The file list is git ls-files --cached --others --exclude-standard, so new files are
# gated before their first commit. ArchUnit gates (G1, G3 to G6) run in the Maven build:
# app/src/test/java/com/conduit360/app/architecture/ArchitectureLawsTest.java
#
#   G2  no ObjectMapper import or construction in src/main/java (Jackson 3 law)
#   G7  no banned starter or bare flyway-core in any pom (locked stack)
#   G8  strict ASCII in .java .xml .yml .yaml .sql .md .ps1 .sh .properties (output law)
#   G9  README.md carries no phase, roadmap or not-implemented wording (docs law)
#   G10 Flyway versions run 1..N with no gap and no duplicate (migration law)
#
# FINDINGS LAW: a real violation is never fixed by weakening a gate. Allowlist that exact
# file and line below with a comment naming the follow-up unit in docs/work.

$ErrorActionPreference = "Stop"
Set-StrictMode -Version 2.0

# Each entry: Gate, File (repo-relative, forward slashes), Line, Unit. Empty today.
$Allowlist = @(
    # @{ Gate = "G8"; File = "path/to/File.java"; Line = 12; Unit = "UNIT-7" }
)

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $files = @(& git -c core.quotepath=off ls-files --cached --others --exclude-standard)
    if ($LASTEXITCODE -ne 0) { throw "git ls-files failed" }
    $files = @($files | Where-Object { $_ -and (Test-Path -LiteralPath $_ -PathType Leaf) } |
        Sort-Object -Unique)

    $script:violations = @()

    function Test-Allowed($gate, $file, $line) {
        foreach ($a in $Allowlist) {
            if ($a.Gate -eq $gate -and $a.File -eq $file -and $a.Line -eq $line) { return $true }
        }
        return $false
    }

    function Add-Violation($gate, $file, $line, $message) {
        if (Test-Allowed $gate $file $line) {
            Write-Host "    ALLOWLISTED: $gate ${file}:$line"
            return
        }
        $script:violations += "${gate} ${file}:${line} - $message"
    }

    function Read-Lines($file) {
        return [System.IO.File]::ReadAllLines((Join-Path $root $file))
    }

    function Invoke-LineGate($gate, $fileList, [string[]]$patterns, $message) {
        foreach ($f in $fileList) {
            $lines = Read-Lines $f
            for ($i = 0; $i -lt $lines.Length; $i++) {
                foreach ($p in $patterns) {
                    if ($lines[$i] -match $p) { Add-Violation $gate $f ($i + 1) $message }
                }
            }
        }
    }

    function Complete-Gate($gate, $description, [scriptblock]$body) {
        $before = $script:violations.Count
        & $body
        $found = $script:violations.Count - $before
        if ($found -eq 0) {
            Write-Host "GATE ${gate}: PASS - $description"
        } else {
            Write-Host "GATE ${gate}: FAIL - $description ($found violation(s))"
        }
    }

    # --- G2 -----------------------------------------------------------------
    Complete-Gate "G2" "no ObjectMapper in src/main/java" {
        $java = $files | Where-Object { $_ -match '(^|/)src/main/java/.*\.java$' }
        Invoke-LineGate "G2" $java @(
            '^\s*import\s+tools\.jackson\.databind\.ObjectMapper\s*;',
            'new\s+ObjectMapper\s*\('
        ) "ObjectMapper is banned; inject or build a JsonMapper"
    }

    # --- G7 -----------------------------------------------------------------
    Complete-Gate "G7" "no banned starters or bare flyway-core in poms" {
        $poms = $files | Where-Object { $_ -match '(^|/)pom\.xml$' }
        Invoke-LineGate "G7" $poms @(
            '<artifactId>\s*spring-boot-starter-web\s*</artifactId>',
            '<artifactId>\s*spring-boot-starter-test\s*</artifactId>',
            '<artifactId>\s*flyway-core\s*</artifactId>'
        ) "banned artifact (use -webmvc, the modular test starters, spring-boot-starter-flyway)"
    }

    # --- G8 -----------------------------------------------------------------
    Complete-Gate "G8" "strict ASCII in source, config and docs" {
        $text = $files | Where-Object { $_ -match '\.(java|xml|yml|yaml|sql|md|ps1|sh|properties)$' }
        foreach ($f in $text) {
            $bytes = [System.IO.File]::ReadAllBytes((Join-Path $root $f))
            $line = 1
            $reported = @{}
            foreach ($b in $bytes) {
                if ($b -eq 10) { $line++; continue }
                if ($b -gt 127 -and -not $reported.ContainsKey($line)) {
                    $reported[$line] = $true
                    Add-Violation "G8" $f $line ("non-ASCII byte 0x{0:X2}" -f $b)
                }
            }
        }
    }

    # --- G9 -----------------------------------------------------------------
    Complete-Gate "G9" "README.md holds only what the system is and how to run it" {
        $readme = $files | Where-Object { $_ -eq "README.md" }
        Invoke-LineGate "G9" $readme @(
            '(?i)\bphases?\b',
            '(?i)\broadmaps?\b',
            '(?i)\bnot\s+(yet\s+)?implemented\b'
        ) "status wording belongs in docs/, not README.md"
    }

    # --- G10 ----------------------------------------------------------------
    Complete-Gate "G10" "Flyway versions 1..N, no gap, no duplicate" {
        $migrations = $files | Where-Object { $_ -match '(^|/)db/migration/[^/]+$' }
        $versions = @{}
        foreach ($m in $migrations) {
            $name = Split-Path -Leaf $m
            if ($name -notmatch '^V(\d+)__[A-Za-z0-9_]+\.sql$') {
                Add-Violation "G10" $m 1 "migration name must be V<integer>__<description>.sql"
                continue
            }
            $v = [int]$Matches[1]
            if ($versions.ContainsKey($v)) {
                Add-Violation "G10" $m 1 "duplicate version V$v (also $($versions[$v]))"
            } else {
                $versions[$v] = $m
            }
        }
        $max = 0
        if ($versions.Count -gt 0) { $max = ($versions.Keys | Measure-Object -Maximum).Maximum }
        for ($v = 1; $v -le $max; $v++) {
            if (-not $versions.ContainsKey($v)) {
                Add-Violation "G10" "db/migration" 0 "gap: V$v missing below V$max"
            }
        }
    }

    Write-Host "gates scanned $($files.Count) files"
    if ($script:violations.Count -gt 0) {
        $script:violations | ForEach-Object { Write-Host "    VIOLATION: $_" }
        Write-Host "VERIFY-GATES: RED - $($script:violations.Count) violation(s)"
        exit 1
    }
    Write-Host "VERIFY-GATES: GREEN"
    exit 0
} finally {
    Pop-Location
}
