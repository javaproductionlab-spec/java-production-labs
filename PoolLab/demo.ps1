param([switch]$SqlServer)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$file = "lite.yaml"
if ($SqlServer) {
    $file = "compose.yaml"
    if (!$env:LAB_PASSWORD) { throw "Set LAB_PASSWORD using the README first." }
}
function Invoke-LabCompose {
    docker compose -f $file @args
    if ($LASTEXITCODE -ne 0) { throw "Docker Compose failed. Check the output above." }
}
try {
    Invoke-LabCompose up -d --build app
    $ready = $false
    for ($i=0; $i -lt 90; $i++) {
        try {
            $reply = Invoke-RestMethod 'http://127.0.0.1:8080/actuator/health' -TimeoutSec 2
            if ($reply.status -eq "UP") { $ready = $true; break }
        } catch { }
        Start-Sleep 2
    }
    if (!$ready) {
        Invoke-LabCompose logs --tail 40
        throw "Application did not become healthy."
    }
    foreach ($mode in "broken","fixed") {
        Write-Host "Testing $mode" -ForegroundColor Cyan
        Invoke-LabCompose run --rm load run -e "MODE=$mode" /scripts/burst.js
    }
} finally {
    Write-Host "To remove the lab, run docker compose -f $file down"
}
