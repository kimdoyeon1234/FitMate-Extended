# The caller owns both the temporary files and their cleanup.
$coordinateRuns = New-Object 'System.Collections.Generic.List[object]'
$coordinatePairs = New-Object 'System.Collections.Generic.List[object]'
$jointIds = @(11,12,13,14,15,16,23,24,25,26,27,28,29,30,31,32)

function Measure-TracePair {
    param($Reference, $Candidate, [string]$CandidatePath)
    if ($Reference.Hash -cne $Candidate.completed_sequence.sha256_be_int64_frame_id_pts_us) { return }
    $first = [IO.BinaryReader]::new([IO.File]::OpenRead($Reference.Path))
    try {
        $second = [IO.BinaryReader]::new([IO.File]::OpenRead($CandidatePath))
        try {
            $distances = @(foreach ($jointId in $jointIds) { ,([Collections.Generic.List[double]]::new()) })
            while ($first.BaseStream.Position -lt $first.BaseStream.Length) {
                $firstId = $first.ReadInt64()
                $secondId = $second.ReadInt64()
                $firstPts = $first.ReadInt64()
                $secondPts = $second.ReadInt64()
                if ($firstId -ne $secondId -or $firstPts -ne $secondPts) { throw 'Coordinate frame/PTS mismatch.' }
                for ($j = 0; $j -lt $jointIds.Count; $j++) {
                    $x = $first.ReadSingle(); $y = $first.ReadSingle()
                    $otherX = $second.ReadSingle(); $otherY = $second.ReadSingle()
                    if ([single]::IsNaN($x) -or [single]::IsNaN($otherX)) { continue }
                    $dx = [double]$x - $otherX
                    $dy = [double]$y - $otherY
                    $distances[$j].Add([Math]::Sqrt($dx * $dx + $dy * $dy))
                }
            }
            if ($second.BaseStream.Position -ne $second.BaseStream.Length) { throw 'Coordinate trace lengths differ.' }
            for ($j = 0; $j -lt $jointIds.Count; $j++) {
                $list = $distances[$j]
                $list.Sort()
                $summary = if ($list.Count) { $list | Measure-Object -Average } else { $null }
                $coordinatePairs.Add([pscustomobject]@{
                    Reference = $Reference.Label
                    Candidate = "$($Candidate.model):$($Candidate.requested_acceleration)"
                    JointID = $jointIds[$j]
                    Matched = $list.Count
                    MeanPx = $summary.Average
                    P95Px = if ($list.Count) { $list[[int][Math]::Ceiling(0.95 * $list.Count) - 1] } else { $null }
                })
            }
        } finally {
            $second.Dispose()
        }
    } finally {
        $first.Dispose()
    }
}

function Save-CoordinateTrace {
    param([string]$Id, $Result)
    $candidate = $Result.candidate_sequence
    $completed = $Result.completed_sequence
    if (!$completed.frames -or !$completed.monotonic_raw_pts -or $Result.joint_quality.coordinate_trace_capped -or
        $candidate.sha256_be_int64_frame_id_pts_us -cne $completed.sha256_be_int64_frame_id_pts_us) { return }
    $null = New-Item -ItemType Directory -Force -Path $traceDirectory
    $tracePath = Join-Path $traceDirectory "$Id.bin"
    try {
        $argsForTrace = @('-s',$Serial,'exec-out','run-as',$package,'cat',"no_backup/pose-video/$Id.joints")
        $capture = Start-Process -FilePath $adb -ArgumentList $argsForTrace -RedirectStandardOutput $tracePath -Wait -PassThru -NoNewWindow
        if ($capture.ExitCode -ne 0 -or (Get-Item -LiteralPath $tracePath).Length -ne ($completed.frames * (16 + $jointIds.Count * 8))) {
            throw 'Private coordinate trace was not retrieved in full.'
        }
        foreach ($prior in $coordinateRuns) { Measure-TracePair -Reference $prior -Candidate $Result -CandidatePath $tracePath }
        $coordinateRuns.Add(@{
            Path = $tracePath; Label = "$($Result.model):$($Result.requested_acceleration)"
            Hash = $completed.sha256_be_int64_frame_id_pts_us
        })
        if ($coordinatePairs.Count) {
            $coordinatePairs | Export-Csv -LiteralPath (Join-Path $output 'coordinate-comparison.csv') -NoTypeInformation -Encoding UTF8
        }
    } finally {
        & $adb -s $Serial shell run-as $package rm -f "no_backup/pose-video/$Id.joints" | Out-Null
    }
}
