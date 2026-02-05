param(
  [int]$ReadWorkers  = 500,   # number of parallel jobs for reads
  [int]$WriteWorkers = 500,   # number of parallel jobs for inserts
  [int]$ReadTotal    = 5000,  # total read requests
  [int]$WriteTotal   = 5000,  # total insert requests
  [string]$BaseUrl   = "http://localhost:8080",
  [int]$IdUpper      = 10000
)

$ErrorActionPreference = "Stop"
$ts = Get-Date -Format "yyyyMMdd_HHmmss"
$art = "artifacts_external_$ts"
New-Item -ItemType Directory -Force -Path $art | Out-Null

function Take-Sample($label) {
  docker exec poc_db psql -U user -d reports -tAc "SELECT pgprof.take_sample('local')" | Out-Null
  (docker exec poc_db psql -U user -d reports -tAc "SELECT max(sample_id) FROM pgprof.samples").Trim()
}

Write-Host "==> PRE pg_profile sample"
$PRE = Take-Sample "pre"
Write-Host "PRE sample_id: $PRE"

# Partition ops per worker
$ReadPerWorker  = [Math]::Ceiling($ReadTotal / [double]$ReadWorkers)
$WritePerWorker = [Math]::Ceiling($WriteTotal / [double]$WriteWorkers)

# Start read jobs
Write-Host "==> Starting $ReadWorkers read workers x $ReadPerWorker ops"
$readJobs = @()
for ($w=1; $w -le $ReadWorkers; $w++) {
  $readJobs += Start-Job -ScriptBlock {
    param($BaseUrl,$Ops,$IdUpper)
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $ok = 0; $fail = 0
    for ($i=1; $i -le $Ops; $i++) {
      $id = Get-Random -Minimum 1 -Maximum ($IdUpper+1)
      try { Invoke-RestMethod "$BaseUrl/api/report/$id" -TimeoutSec 10 | Out-Null; $ok++ }
      catch { $fail++ }
    }
    $sw.Stop()
    [PSCustomObject]@{ok=$ok;fail=$fail;ms=$sw.Elapsed.TotalMilliseconds}
  } -ArgumentList $BaseUrl,$ReadPerWorker,$IdUpper
}

# Start write jobs
Write-Host "==> Starting $WriteWorkers insert workers x $WritePerWorker ops"
$writeJobs = @()
for ($w=1; $w -le $WriteWorkers; $w++) {
  $writeJobs += Start-Job -ScriptBlock {
    param($BaseUrl,$Ops)
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $ok = 0; $fail = 0
    for ($i=1; $i -le $Ops; $i++) {
      try { Invoke-RestMethod -Method Post "$BaseUrl/api/report" -TimeoutSec 15 | Out-Null; $ok++ }
      catch { $fail++ }
    }
    $sw.Stop()
    [PSCustomObject]@{ok=$ok;fail=$fail;ms=$sw.Elapsed.TotalMilliseconds}
  } -ArgumentList $BaseUrl,$WritePerWorker
}

# Capture docker stats snapshots while jobs run
Write-Host "==> Capturing docker stats..."
$statsFile = Join-Path $art "docker_stats_external.txt"
1..10 | ForEach-Object {
  docker stats --no-stream | Out-File -Append $statsFile
  Start-Sleep -Seconds 2
}

# Wait and collect
$readRes  = Receive-Job -Job $readJobs  -Wait
$writeRes = Receive-Job -Job $writeJobs -Wait

# Aggregate
$readsOk   = ($readRes  | Measure-Object ok   -Sum).Sum
$readsFail = ($readRes  | Measure-Object fail -Sum).Sum
$readsMs   = ($readRes  | Measure-Object ms   -Sum).Sum
$writesOk  = ($writeRes | Measure-Object ok   -Sum).Sum
$writesFail= ($writeRes | Measure-Object fail -Sum).Sum
$writesMs  = ($writeRes | Measure-Object ms   -Sum).Sum

# NOTE: This RPS is based on the slowest worker block time.
$readsRps  = ($ReadTotal) / (($readRes | Measure-Object ms -Maximum).Maximum / 1000.0)
$writesRps = ($WriteTotal) / (($writeRes| Measure-Object ms -Maximum).Maximum / 1000.0)

$summary = [PSCustomObject]@{
  read_concurrency   = $ReadWorkers
  read_total         = $ReadTotal
  read_success       = $readsOk
  read_fail          = $readsFail
  read_rps_estimate  = [Math]::Round($readsRps,1)

  write_concurrency  = $WriteWorkers
  write_total        = $WriteTotal
  write_success      = $writesOk
  write_fail         = $writesFail
  write_rps_estimate = [Math]::Round($writesRps,1)
}

$summary | ConvertTo-Json | Out-File (Join-Path $art "external_summary.json")
Write-Host "==> Summary:"; $summary

# POST sample + report
Write-Host "==> POST pg_profile sample"
$POST = Take-Sample "post"
Write-Host "POST sample_id: $POST"

# Export pg_profile HTML to host
docker exec poc_db bash -lc "psql -U user -d reports -t -A -P pager=off -c \"SELECT pgprof.get_report_html($PRE,$POST)\" > /tmp/pg_profile_report_external.html"
docker cp poc_db:/tmp/pg_profile_report_external.html (Join-Path $art "pg_profile_report_external.html")

Write-Host "==> Done. Artifacts in $art"
