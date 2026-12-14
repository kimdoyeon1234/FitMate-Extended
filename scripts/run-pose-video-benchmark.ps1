param(
    [Parameter(Mandatory = $true)][string]$VideoPath,
    [string]$Serial,
    [string]$OutputDirectory = (Join-Path $env:LOCALAPPDATA ('FitMate/pose-video/' + (Get-Date -Format 'yyyyMMdd-HHmmss'))),
    [ValidateSet('Both','Realtime','Throughput')][string]$Mode = 'Both',
    [ValidateSet('Legacy','Optimized','Verify','VerifyLegacy')][string]$Pipeline = 'Legacy',
    [ValidateSet('All','MediaPipe','MLKit')][string]$OnlyModel = 'All',
    [ValidateSet('All','CPU','Hardware')][string]$OnlyAcceleration = 'All',
    [ValidateRange(0,600)][int]$WarmupSeconds = 10,
    [ValidateRange(0,3600)][int]$MeasurementSeconds = 0,
    [ValidateRange(1,5)][int]$Repeats = 1,
    [ValidateRange(30,86400)][int]$ResultTimeoutSeconds = 3600,
    [string]$SelectConditions,
    [string]$SmokeResults,
    [switch]$CompareCoordinates,
    [ValidateRange(0,1800)][int]$CooldownTimeoutSeconds = 300,
    [switch]$Smoke
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$video = (Resolve-Path -LiteralPath $VideoPath).Path
if ([IO.Path]::GetExtension($video) -ine '.mp4') { throw 'MP4 input required.' }
$hash = (Get-FileHash -LiteralPath $video -Algorithm SHA256).Hash.ToLowerInvariant()
$adb = (Get-Command adb).Source
$package = 'com.fitmate.app'
$activity = "$package/com.fitmate.presentation.workout.pose.PoseVideoBenchmarkActivity"
$devices = @(& $adb devices | ForEach-Object { if ($_ -match '^([^\s]+)\s+device\s*$') { $Matches[1] } })
if ($LASTEXITCODE -ne 0) { throw 'adb devices failed.' }
if (!$Serial -and $devices.Count -eq 1) { $Serial = $devices[0] }
if (!$Serial -or $Serial -notin $devices -or $Serial -notmatch '^[a-zA-Z0-9_.:-]+$') {
    throw 'Connect and authorize a device, then select it with -Serial if needed.'
}
if ($Smoke) {
    $WarmupSeconds = 0
    $MeasurementSeconds = 3
    $Repeats = 1
}
$null = New-Item -ItemType Directory -Path $OutputDirectory -Force
$output = (Resolve-Path -LiteralPath $OutputDirectory).Path
if ($output -eq $repo -or $output.StartsWith($repo + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Choose an output directory outside the Git working tree.'
}
$utf8 = New-Object System.Text.UTF8Encoding($false)
function Invoke-Adb {
    param([string[]]$Arguments)
    $lines = & $adb -s $Serial @Arguments
    if ($LASTEXITCODE -ne 0) { throw "ADB command failed: $($Arguments[0])" }
    $lines
}
function Get-ThermalStatus {
    $thermal = (Invoke-Adb -Arguments @('shell','dumpsys','thermalservice')) -join " "
    if ($thermal -match '(?i)Thermal Status:\s*(\d+)') { return [int]$Matches[1] }
    return $null
}
function Copy-Video {
    $staging = '/data/local/tmp/fitmate-pose-' + [guid]::NewGuid().ToString('N')
    try {
        Invoke-Adb -Arguments @('shell', "umask 077; mkdir $staging") | Out-Null
        Invoke-Adb -Arguments @('push', $video, "$staging/input.mp4") | Out-Null
        Invoke-Adb -Arguments @('shell', "cat $staging/input.mp4 | run-as $package sh -c 'cat > no_backup/pose-video/input.mp4'") | Out-Null
    } finally {
        & $adb -s $Serial shell "rm -f $staging/input.mp4; rmdir $staging" | Out-Null
    }
    $remoteDigest = (Invoke-Adb -Arguments @('shell','run-as',$package,'toybox','sha256sum','no_backup/pose-video/input.mp4')) -join ''
    if (!$remoteDigest.StartsWith($hash, [StringComparison]::OrdinalIgnoreCase)) { throw 'Video SHA-256 mismatch.' }
}
function Save-DeviceRun {
    param([string]$Id, [string]$Path)
    $captureArgs = @('-s',$Serial,'exec-out','run-as',$package,'cat',"no_backup/pose-video/$Id.json")
    $capture = Start-Process -FilePath $adb -ArgumentList $captureArgs -RedirectStandardOutput $Path -Wait -PassThru -NoNewWindow
    if ($capture.ExitCode -ne 0) { throw 'Could not retrieve device JSON.' }
    [IO.File]::ReadAllText($Path, $utf8) | ConvertFrom-Json
}
$traceDirectory = Join-Path $output ('.private-joints-' + [guid]::NewGuid().ToString('N'))
. (Join-Path $PSScriptRoot 'pose-video-coordinate-comparison.ps1')

$conditions = @(
    @{ Model = 'MEDIAPIPE_LITE'; Acceleration = 'CPU'; Label = 'CPU' },
    @{ Model = 'MEDIAPIPE_LITE'; Acceleration = 'HARDWARE'; Label = 'GPU' },
    @{ Model = 'MEDIAPIPE_FULL'; Acceleration = 'CPU'; Label = 'CPU' },
    @{ Model = 'MEDIAPIPE_FULL'; Acceleration = 'HARDWARE'; Label = 'GPU' },
    @{ Model = 'MEDIAPIPE_HEAVY'; Acceleration = 'CPU'; Label = 'CPU' },
    @{ Model = 'MEDIAPIPE_HEAVY'; Acceleration = 'HARDWARE'; Label = 'GPU' },
    @{ Model = 'ML_KIT_BASE'; Acceleration = 'CPU'; Label = 'CPU' },
    @{ Model = 'ML_KIT_BASE'; Acceleration = 'HARDWARE'; Label = 'CPU_GPU' },
    @{ Model = 'ML_KIT_ACCURATE'; Acceleration = 'CPU'; Label = 'CPU' },
    @{ Model = 'ML_KIT_ACCURATE'; Acceleration = 'HARDWARE'; Label = 'CPU_GPU' }
)
if ($Pipeline -in @('Verify','VerifyLegacy')) { $Mode = 'Throughput' }
if ($OnlyModel -eq 'MediaPipe') { $conditions = @($conditions | Where-Object { $_.Model -like 'MEDIAPIPE_*' }) }
if ($OnlyModel -eq 'MLKit') { $conditions = @($conditions | Where-Object { $_.Model -like 'ML_KIT_*' }) }
if ($OnlyAcceleration -ne 'All') {
    $conditions = @($conditions | Where-Object { $_.Acceleration -eq $OnlyAcceleration })
}
if ($SelectConditions) {
    $selected = $SelectConditions.Split(',')
    $conditions = @($conditions | Where-Object { ('{0}:{1}' -f $_.Model,$_.Label) -in $selected })
}
if (!$conditions.Count) { throw 'No matching benchmark conditions.' }
$approved = $null
if ($SmokeResults) {
    $approved = @((Get-Content -LiteralPath $SmokeResults -Raw | ConvertFrom-Json).runs |
        Where-Object { $_.status -eq 'success' -and $_.metrics.valid_frames -gt 0 } |
        ForEach-Object { '{0}:{1}' -f $_.model,$_.requested_acceleration })
}
$pipelineName = if ($Pipeline -eq 'VerifyLegacy') { 'VERIFY_LEGACY' } else { $Pipeline.ToUpperInvariant() }
$modes = switch ($Mode) { 'Both' { 'REALTIME'; 'THROUGHPUT' }; 'Realtime' { 'REALTIME' }; 'Throughput' { 'THROUGHPUT' } }
$rows = New-Object 'System.Collections.Generic.List[object]'
$deviceModel = (Invoke-Adb -Arguments @('shell','getprop','ro.product.model')) -join ''
$androidVersion = (Invoke-Adb -Arguments @('shell','getprop','ro.build.version.release')) -join ''
function Save-Summary {
    $archive = @{ schemaVersion = 2; schema_version = 2; runs = @($rows.ToArray()) }
    [IO.File]::WriteAllText((Join-Path $output 'benchmark.json'), ($archive | ConvertTo-Json -Depth 30), $utf8)
    $comparison = $rows | ForEach-Object {
        [PSCustomObject]@{
            Model = $_.model; Request = $_.requested_acceleration; Mode = $_.video_mode; Repeat = $_.repeat
            Pipeline = $_.pipeline; Status = $_.status; Reason = $_.reason; Backend = $_.actual_backend_status
            ValidFPS = $_.metrics.valid_fps; ValidPercent = $_.metrics.detection.valid_percent
            MeanMs = $_.metrics.frame_to_result_latency.mean_ms; P50Ms = $_.metrics.frame_to_result_latency.p50_ms
            P95Ms = $_.metrics.frame_to_result_latency.p95_ms; P99Ms = $_.metrics.frame_to_result_latency.p99_ms
            SDKMeanMs = $_.metrics.sdk_latency.mean_ms; DecodeMeanMs = $_.video_decode_latency.mean_ms
            CopyMeanMs = $_.image_copy_latency.mean_ms; RotationMeanMs = $_.image_rotation_latency.mean_ms
            DropPercent = $_.playback_drop_percent; ThermalStart = $_.thermal_status_start; ThermalEnd = $_.thermal_status_end
        }
    }
    $comparison | Export-Csv -LiteralPath (Join-Path $output 'comparison.csv') -NoTypeInformation -Encoding UTF8
}
Push-Location $repo
try {
    & .\gradlew.bat :app:assembleDebug '-PposeExperiment=true' --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Experiment Debug build failed.' }
    $apk = Join-Path $repo 'app/build/outputs/apk/debug/app-debug.apk'
    Invoke-Adb -Arguments @('install','-r',$apk)
    Invoke-Adb -Arguments @('shell','run-as',$package,'mkdir','-p','no_backup/pose-video')
    try {
        Copy-Video
        foreach ($repeat in 1..$Repeats) {
            $order = @(0..($conditions.Count - 1) | ForEach-Object { ($_ + $repeat - 1) % $conditions.Count })
            $modeOrder = @($modes)
            if ($repeat % 2 -eq 0) { [array]::Reverse($modeOrder); [array]::Reverse($order) }
            foreach ($videoMode in $modeOrder) {
                foreach ($index in $order) {
                    $condition = $conditions[$index]
                    $id = 'video-' + [guid]::NewGuid().ToString('N')
                    $path = Join-Path $output "$id.json"
                    $current = @{
                        schemaVersion = 2; schema_version = 2; experiment_id = $id; repeat = $repeat
                        status = 'interrupted'; reason = 'Host did not receive a terminal result.'
                        started_at_utc = [DateTimeOffset]::UtcNow.ToString('o')
                        input_source = 'video'; measurement_method = 'automatic'; video_mode = $videoMode; pipeline = $pipelineName
                        model = $condition.Model; requested_acceleration = $condition.Label; actual_backend_status = 'unverified'
                        device_model = $deviceModel; android_version = $androidVersion; video_sha256 = $hash
                        warmup_target_seconds = $WarmupSeconds; measurement_target_seconds = $MeasurementSeconds
                    }
                    [IO.File]::WriteAllText($path, ($current | ConvertTo-Json -Depth 30), $utf8)
                    $started = $false
                    $timeout = $false
                    $progress = $null
                    $collectCoordinates = $CompareCoordinates.IsPresent -and $videoMode -eq 'THROUGHPUT'
                    try {
                        if ($null -ne $approved -and ('{0}:{1}' -f $condition.Model,$condition.Label) -notin $approved) {
                            $current['status'] = 'not_run'
                            $current['reason'] = 'No successful smoke run with valid detection.'
                            continue
                        }
                        $cooldown = [Diagnostics.Stopwatch]::StartNew()
                        $thermal = Get-ThermalStatus
                        while ($null -ne $thermal -and $thermal -ge 2 -and $cooldown.Elapsed.TotalSeconds -lt $CooldownTimeoutSeconds) {
                            Start-Sleep -Seconds 5
                            $thermal = Get-ThermalStatus
                        }
                        $current['host_thermal_status_before_launch'] = $thermal
                        if ($null -ne $thermal -and $thermal -ge 2) { throw 'Thermal cooldown timed out before launch.' }
                        Invoke-Adb -Arguments @('shell','am','force-stop',$package)
                        $launch = Invoke-Adb -Arguments @('shell','am','start','-n',$activity,
                            '--es','run_id',$id,'--es','model',$condition.Model,'--es','acceleration',$condition.Acceleration,
                            '--es','mode',$videoMode,'--es','video_sha256',$hash,'--es','pipeline',$pipelineName,
                            '--ei','warmup_seconds',"$WarmupSeconds",'--ei','measurement_seconds',"$MeasurementSeconds",
                            '--ez','compare_coordinates',"$collectCoordinates".ToLowerInvariant())
                        if (($launch -join ' ') -match 'Error|Exception') { throw ($launch -join ' ') }
                        $started = $true
                        $wait = [Diagnostics.Stopwatch]::StartNew()
                        $lastProgress = 0
                        $initLimit = if ($condition.Model -eq 'MEDIAPIPE_HEAVY') { 150 } else { 90 }
                        $stallLimit = if ($condition.Model -eq 'MEDIAPIPE_HEAVY') { 120 } else { 75 }
                        $lastHeartbeat = 0
                        while ($true) {
                            & $adb -s $Serial shell run-as $package test -f "no_backup/pose-video/$id.json"
                            if ($LASTEXITCODE -eq 0) { break }
                            & $adb -s $Serial shell run-as $package test -f "no_backup/pose-video/$id.progress.json"
                            if ($LASTEXITCODE -eq 0) {
                                $raw = & $adb -s $Serial exec-out run-as $package cat "no_backup/pose-video/$id.progress.json"
                                try {
                                    $next = ($raw -join '') | ConvertFrom-Json
                                    if ($next.sequence -gt $lastProgress) {
                                        $progress = $next
                                        $lastProgress = $next.sequence
                                        $lastHeartbeat = $wait.Elapsed.TotalSeconds
                                    }
                                } catch { }
                            }
                            $elapsed = $wait.Elapsed.TotalSeconds
                            if ($elapsed -ge $ResultTimeoutSeconds -or
                                ($elapsed -ge $initLimit -and $progress.phase -ne 'streaming') -or
                                ($progress.phase -eq 'streaming' -and $elapsed - $lastHeartbeat -ge $stallLimit)) {
                                $timeout = $true
                                $limitName = if ($elapsed -ge $ResultTimeoutSeconds) { 'wall-clock' }
                                    elseif ($progress.phase -ne 'streaming') { 'initialization' }
                                    else { 'no-progress' }
                                throw "Device result timed out ($limitName)."
                            }
                            Start-Sleep -Seconds 2
                        }
                        $result = Save-DeviceRun -Id $id -Path (Join-Path $output "$id.download")
                        Remove-Item -LiteralPath (Join-Path $output "$id.download")
                        $result | Add-Member -NotePropertyName repeat -NotePropertyValue $repeat
                        $result | Add-Member -NotePropertyName host_thermal_status_before_launch -NotePropertyValue $thermal
                        $current = $result
                        if ($collectCoordinates -and $result.status -eq 'success' -and !$result.coordinate_trace_error) {
                            Save-CoordinateTrace -Id $id -Result $result
                        }
                    } catch {
                        if ($current -isnot [System.Collections.IDictionary]) {
                            $current | Add-Member -NotePropertyName coordinate_trace_error -NotePropertyValue $_.Exception.Message -Force
                        } else {
                            $current['status'] = if ($timeout) { 'timeout' } elseif ($started) { 'interrupted' } else { 'failed' }
                            $current['reason'] = $_.Exception.Message
                            $current['finished_at_utc'] = [DateTimeOffset]::UtcNow.ToString('o')
                            if ($null -ne $progress) { $current['partial_progress'] = $progress }
                        }
                        if ($started) { & $adb -s $Serial shell am force-stop $package | Out-Null }
                    } finally {
                        [IO.File]::WriteAllText($path, ($current | ConvertTo-Json -Depth 30), $utf8)
                        $rows.Add($current)
                        Save-Summary
                    }
                }
            }
        }
    } finally {
        & $adb -s $Serial shell am force-stop $package | Out-Null
        & $adb -s $Serial shell "run-as $package sh -c 'rm -f no_backup/pose-video/input.mp4 no_backup/pose-video/*.progress.json* no_backup/pose-video/*.joints*'" | Out-Null
        if (Test-Path -LiteralPath $traceDirectory) { Remove-Item -LiteralPath $traceDirectory -Recurse -Force }
    }
    Import-Csv (Join-Path $output 'comparison.csv') | Format-Table Model,Request,Mode,Status,ValidFPS,MeanMs,P95Ms
    Write-Output "Results: $output"
    if (@($rows | Where-Object { $_.status -notin @('success','not_run') }).Count -gt 0) {
        throw 'One or more conditions failed or were interrupted. See the saved JSON.'
    }
} finally {
    Pop-Location
}
