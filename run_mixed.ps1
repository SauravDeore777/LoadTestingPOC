param(
  [int]$ReadConc   = 500,
  [int]$WriteConc  = 500,
  [int]$ReadTotal  = 5000,
  [int]$WriteTotal = 5000,
  [string]$BaseUrl = "http://localhost:8080",
  [string]$DbContainer  = "poc_db",
  [string]$AppContainer = "poc_app"
)

function Exec-PSQL([string]$sql) {
  docker exec $DbContainer psql -U user -d reports -t -A -P pager=off -c $sql
}

# --- Prep output folder ---
$ts  = (Get-Date).ToString("yyyyMMdd_HHmmss")
$out = "artifacts_mixed_$ts"
New-Item -ItemType Directory $out | Out-Null

Write-Host "==> Taking PRE sample"
Exec-PSQL "SELECT pgprof.take_sample('local');" | Out-Null
$PRE = (Exec-PSQL "SELECT max(sample_id) FROM pgprof.samples").Trim()
"PRE sample_id: $PRE" | Out-File "$out\_summary.txt"

# --- Kick off concurrent READ & INSERT jobs ---
Write-Host "==> Starting jobs: $ReadConc reads / $WriteConc inserts"
$readJob = Start-Job -ScriptBlock {
  param($url,$rc,$rt)
  Invoke-RestMethod "$url/load/read?concurrency=$rc&totalRequests=$rt&uniqueIds=true&idRangeUpper=10000&useVirtual=false" -ErrorAction Stop
} -ArgumentList $BaseUrl,$ReadConc,$ReadTotal

$insJob = Start-Job -ScriptBlock {
  param($url,$wc,$wt)
  Invoke-RestMethod "$url/load/insert?concurrency=$wc&totalRequests=$wt&useVirtual=false" -ErrorAction Stop
} -ArgumentList $BaseUrl,$WriteConc,$WriteTotal

# --- Poll docker stats until both jobs complete (use job Ids) ---
Write-Host "==> Capturing docker stats while jobs run..."
$dockStats = Join-Path $out "docker_stats_mixed.txt"

do {
  docker stats --no-stream | Out-File -Append $dockStats
  Start-Sleep -Seconds 2
  $rState = (Get-Job -Id $readJob.Id).State
  $wState = (Get-Job -Id $insJob.Id).State
} while ( ($rState -eq 'Running') -or ($wState -eq 'Running') )

# --- Collect results ---
Write-Host "==> Receiving results"
$readRes = Receive-Job -Job $readJob -Wait -ErrorAction SilentlyContinue
$insRes  = Receive-Job -Job $insJob  -Wait -ErrorAction SilentlyContinue
$readRes | ConvertTo-Json -Depth 5 | Out-File "$out\mixed_read_result.json" -Encoding UTF8
$insRes  | ConvertTo-Json -Depth 5 | Out-File "$out\mixed_insert_result.json" -Encoding UTF8

# --- POST sample ---
Write-Host "==> Taking POST sample"
Exec-PSQL "SELECT pgprof.take_sample('local');" | Out-Null
$POST = (Exec-PSQL "SELECT max(sample_id) FROM pgprof.samples").Trim()
"POST sample_id: $POST" | Out-File "$out\_summary.txt" -Append

# --- Pick the right pg_profile report function ---
$fn = (Exec-PSQL @"
SELECT CASE
  WHEN EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
               WHERE n.nspname='pgprof' AND p.proname='get_report_html') THEN 'get_report_html'
  WHEN EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
               WHERE n.nspname='pgprof' AND p.proname='get_report') THEN 'get_report'
  ELSE 'NONE' END;
"@).Trim()

$reportPath = Join-Path $out "pg_profile_report_mixed.html"
Write-Host "==> Exporting pg_profile report with function: $fn  ($PRE -> $POST)"

if ($fn -eq 'NONE') {
  Write-Warning "No report function found in schema pgprof. Run: docker exec -it $DbContainer psql -U user -d reports -c '\df+ pgprof.*get*report*'"
} else {
  Exec-PSQL "SELECT pgprof.$fn($PRE,$POST)" | Out-File $reportPath -Encoding UTF8
  "Report: $reportPath" | Out-File "$out\_summary.txt" -Append
}

# --- DB settings & stats snapshots ---
Exec-PSQL "SELECT name,setting,unit FROM pg_settings WHERE name IN ('shared_buffers','work_mem','effective_cache_size','wal_buffers','track_io_timing');" | Out-File "$out\db_settings.txt"
Exec-PSQL "SELECT * FROM pg_stat_bgwriter;" | Out-File "$out\bgwriter.txt"
Exec-PSQL "SELECT datname, blks_read, blks_hit, tup_returned, tup_fetched, tup_inserted FROM pg_stat_database WHERE datname='reports';" | Out-File "$out\stat_database.txt"
Exec-PSQL "SELECT relname, heap_blks_read, heap_blks_hit FROM pg_statio_user_tables ORDER BY heap_blks_read DESC LIMIT 10;" | Out-File "$out\stio_tables.txt"

# --- Container cgroup memory snapshot (bytes) ---
docker exec $DbContainer  cat /sys/fs/cgroup/memory.current | Out-File "$out\db_cgroup_mem_bytes.txt"
docker exec $AppContainer cat /sys/fs/cgroup/memory.current | Out-File "$out\app_cgroup_mem_bytes.txt"

Write-Host "==> Done. Artifacts in: $out"
Write-Host "   - mixed_read_result.json"
Write-Host "   - mixed_insert_result.json"
Write-Host "   - pg_profile_report_mixed.html (uses $fn)"
Write-Host "   - docker_stats_mixed.txt"
Write-Host "   - db_settings.txt, bgwriter.txt, stat_database.txt, stio_tables.txt"
Write-Host "   - db_cgroup_mem_bytes.txt, app_cgroup_mem_bytes.txt"
