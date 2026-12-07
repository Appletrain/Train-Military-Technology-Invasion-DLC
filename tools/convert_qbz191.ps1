param(
    [Parameter(Mandatory = $true)][string]$Src,
    [Parameter(Mandatory = $true)][string]$OutDir
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Web.Extensions
$TexPath = Join-Path $OutDir 'textures\item\mechanical_rifle.png'
$ModelPath = Join-Path $OutDir 'models\item\mechanical_rifle.json'

$ser = New-Object System.Web.Script.Serialization.JavaScriptSerializer
$ser.MaxJsonLength = 67108864
$ser.RecursionLimit = 256
$data = $ser.DeserializeObject([IO.File]::ReadAllText($Src))

$res = $data['resolution']
$TEX_W = 256
$TEX_H = 256
if ($res -and $res['width']) { $TEX_W = [int]$res['width'] }
if ($res -and $res['height']) { $TEX_H = [int]$res['height'] }

$textures = $data['textures']
if (-not $textures -or $textures.Count -lt 1 -or -not $textures[0]['source']) { throw 'No embedded texture' }
$srcTex = [string]$textures[0]['source']
if ($srcTex -notmatch '^data:image/png;base64,(.+)$') { throw 'Texture not base64 png' }
New-Item -ItemType Directory -Force -Path (Split-Path $TexPath) | Out-Null
[IO.File]::WriteAllBytes($TexPath, [Convert]::FromBase64String($Matches[1]))
Write-Output "Wrote texture $TexPath $((Get-Item $TexPath).Length)"

function Mat-Identity { return [double[]](1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1) }
function Mat-Mul($a, $b) {
    $o = New-Object double[] 16
    for ($c = 0; $c -lt 4; $c++) {
        for ($r = 0; $r -lt 4; $r++) {
            $o[$c*4+$r] = $a[$r]*$b[$c*4] + $a[4+$r]*$b[$c*4+1] + $a[8+$r]*$b[$c*4+2] + $a[12+$r]*$b[$c*4+3]
        }
    }
    return $o
}
function Mat-Translate($x,$y,$z) {
    $m = Mat-Identity
    $m[12]=$x; $m[13]=$y; $m[14]=$z
    return $m
}
function Mat-RotateAxis($axis, $deg) {
    $rad = $deg * [Math]::PI / 180
    $c = [Math]::Cos($rad); $s = [Math]::Sin($rad)
    if ($axis -eq 0) { return [double[]](1,0,0,0, 0,$c,$s,0, 0,-$s,$c,0, 0,0,0,1) }
    if ($axis -eq 1) { return [double[]]($c,0,-$s,0, 0,1,0,0, $s,0,$c,0, 0,0,0,1) }
    return [double[]]($c,$s,0,0, -$s,$c,0,0, 0,0,1,0, 0,0,0,1)
}
function Mat-RotateAround($origin, $rotation) {
    $m = Mat-Translate $origin[0] $origin[1] $origin[2]
    if ($rotation[0]) { $m = Mat-Mul $m (Mat-RotateAxis 0 $rotation[0]) }
    if ($rotation[1]) { $m = Mat-Mul $m (Mat-RotateAxis 1 $rotation[1]) }
    if ($rotation[2]) { $m = Mat-Mul $m (Mat-RotateAxis 2 $rotation[2]) }
    $m = Mat-Mul $m (Mat-Translate (-$origin[0]) (-$origin[1]) (-$origin[2]))
    return $m
}
function Transform-Point($m, $p) {
    $x=$p[0]; $y=$p[1]; $z=$p[2]
    return [double[]](
        ($m[0]*$x + $m[4]*$y + $m[8]*$z + $m[12]),
        ($m[1]*$x + $m[5]*$y + $m[9]*$z + $m[13]),
        ($m[2]*$x + $m[6]*$y + $m[10]*$z + $m[14])
    )
}
function Vec3($v, $fallback) {
    if (-not $v) { return [double[]]$fallback }
    return [double[]]([double]$v[0], [double]$v[1], [double]$v[2])
}
function Round3($n) { return [Math]::Round([double]$n, 3) }

$groupByUuid = @{}
foreach ($g in @($data['groups'])) {
    if ($g -and $g['uuid']) { $groupByUuid[[string]$g['uuid']] = $g }
}
$parentOf = @{}
function Walk-Outliner($nodes, $parentUuid) {
    foreach ($node in @($nodes)) {
        if ($null -eq $node) { continue }
        if ($node -is [string]) {
            $script:parentOf[$node] = $parentUuid
        } elseif ($node['uuid']) {
            $script:parentOf[[string]$node['uuid']] = $parentUuid
            Walk-Outliner $node['children'] ([string]$node['uuid'])
        }
    }
}
Walk-Outliner $data['outliner'] $null

function Group-Chain($elementUuid) {
    $chain = New-Object System.Collections.Generic.List[object]
    $cur = $script:parentOf[$elementUuid]
    while ($cur) {
        if ($script:groupByUuid.ContainsKey($cur)) { $chain.Add($script:groupByUuid[$cur]) }
        $cur = $script:parentOf[$cur]
    }
    $chain.Reverse()
    return $chain
}
function Bake-Parents($el) {
    $m = Mat-Identity
    foreach ($g in (Group-Chain ([string]$el['uuid']))) {
        if ($g.ContainsKey('export') -and $g['export'] -eq $false) { continue }
        $origin = Vec3 $g['origin'] @(0,0,0)
        $rot = Vec3 $g['rotation'] @(0,0,0)
        if ($rot[0] -or $rot[1] -or $rot[2]) { $m = Mat-Mul $m (Mat-RotateAround $origin $rot) }
    }
    return $m
}

$ALLOWED = @(-45, -22.5, 0, 22.5, 45)
function Snap-Angle($v) {
    $best = 0.0; $bestD = [double]::PositiveInfinity
    foreach ($a in $ALLOWED) {
        $d = [Math]::Abs($v - $a)
        if ($d -lt $bestD) { $bestD = $d; $best = $a }
    }
    return $best
}
function Is-Allowed($v) {
    foreach ($a in $ALLOWED) { if ([Math]::Abs($v - $a) -lt 0.05) { return $a } }
    return $null
}
function Is-Identity($m) {
    $id = Mat-Identity
    for ($i = 0; $i -lt 16; $i++) { if ([Math]::Abs($m[$i] - $id[$i]) -gt 1e-4) { return $false } }
    return $true
}
function Approx-JavaRotation($m, $origin) {
    $ox=$origin[0]; $oy=$origin[1]; $oz=$origin[2]
    $x1 = Transform-Point $m @(($ox+1), $oy, $oz)
    $y1 = Transform-Point $m @($ox, ($oy+1), $oz)
    $z1 = Transform-Point $m @($ox, $oy, ($oz+1))
    $o1 = Transform-Point $m @($ox, $oy, $oz)
    $X = @(($x1[0]-$o1[0]), ($x1[1]-$o1[1]), ($x1[2]-$o1[2]))
    $Y = @(($y1[0]-$o1[0]), ($y1[1]-$o1[1]), ($y1[2]-$o1[2]))
    $Z = @(($z1[0]-$o1[0]), ($z1[1]-$o1[1]), ($z1[2]-$o1[2]))
    function Near($a,$b) { return ([Math]::Abs($a-$b) -lt 0.02) }
    if ((Near $X[0] 1) -and (Near $X[1] 0) -and (Near $X[2] 0) -and (Near $Y[0] 0) -and (Near $Y[1] 1) -and (Near $Y[2] 0)) {
        return $null
    }
    $angX = [Math]::Atan2($Y[2], $Y[1]) * 180 / [Math]::PI
    $angY = [Math]::Atan2($X[2], $X[0]) * 180 / [Math]::PI
    $angZ = [Math]::Atan2($X[1], $X[0]) * 180 / [Math]::PI
    $candidates = @(
        @{ axis='x'; angle=$angX; err=([Math]::Sqrt($X[1]*$X[1]+$X[2]*$X[2]) + [Math]::Abs($Y[0]) + [Math]::Abs($Z[0])) },
        @{ axis='y'; angle=$angY; err=([Math]::Sqrt($Y[0]*$Y[0]+$Y[2]*$Y[2]) + [Math]::Abs($X[1]) + [Math]::Abs($Z[1])) },
        @{ axis='z'; angle=$angZ; err=([Math]::Sqrt($Z[0]*$Z[0]+$Z[1]*$Z[1]) + [Math]::Abs($X[2]) + [Math]::Abs($Y[2])) }
    ) | Sort-Object err
    $best = $candidates[0]
    $snapped = Snap-Angle $best.angle
    if ([Math]::Abs($snapped) -lt 0.01) { return $null }
    return @{ angle=$snapped; axis=$best.axis; origin=$o1 }
}

function Convert-Element($el) {
    if ($el.ContainsKey('export') -and $el['export'] -eq $false) { return $null }
    $parentM = Bake-Parents $el
    $from = Vec3 $el['from'] @(0,0,0)
    $to = Vec3 $el['to'] @(0,0,0)
    $origin = Vec3 $el['origin'] @((($from[0]+$to[0])/2), (($from[1]+$to[1])/2), (($from[2]+$to[2])/2))
    $eRot = Vec3 $el['rotation'] @(0,0,0)
    $fullM = $parentM
    if ($eRot[0] -or $eRot[1] -or $eRot[2]) { $fullM = Mat-Mul $parentM (Mat-RotateAround $origin $eRot) }
    $corners = @()
    foreach ($x in @($from[0], $to[0])) {
        foreach ($y in @($from[1], $to[1])) {
            foreach ($z in @($from[2], $to[2])) { $corners += ,(Transform-Point $fullM @($x,$y,$z)) }
        }
    }
    $nz = @()
    for ($i = 0; $i -lt 3; $i++) { if ([Math]::Abs($eRot[$i]) -gt 0.01) { $nz += $i } }
    $outFrom = $null; $outTo = $null; $outRot = $null
    if ((Is-Identity $parentM) -and $nz.Count -le 1) {
        $outFrom = [double[]]$from.Clone()
        $outTo = [double[]]$to.Clone()
        if ($nz.Count -eq 1) {
            $axis = @('x','y','z')[$nz[0]]
            $ang = Is-Allowed $eRot[$nz[0]]
            if ($null -eq $ang) { $ang = Snap-Angle $eRot[$nz[0]] }
            if ([Math]::Abs($ang) -gt 0.01) {
                $outRot = @{ angle=$ang; axis=$axis; origin=@((Round3 $origin[0]), (Round3 $origin[1]), (Round3 $origin[2])) }
            }
        }
    } else {
        $fit = Approx-JavaRotation $fullM $origin
        if ($fit -and [Math]::Abs($fit.angle) -gt 0.01) {
            $neg = [double[]](0,0,0)
            if ($fit.axis -eq 'x') { $neg[0] = -$fit.angle }
            elseif ($fit.axis -eq 'y') { $neg[1] = -$fit.angle }
            else { $neg[2] = -$fit.angle }
            $invM = Mat-RotateAround $fit.origin $neg
            $min = [double[]]([double]::PositiveInfinity, [double]::PositiveInfinity, [double]::PositiveInfinity)
            $max = [double[]]([double]::NegativeInfinity, [double]::NegativeInfinity, [double]::NegativeInfinity)
            foreach ($c in $corners) {
                $lc = Transform-Point $invM $c
                for ($i = 0; $i -lt 3; $i++) {
                    if ($lc[$i] -lt $min[$i]) { $min[$i] = $lc[$i] }
                    if ($lc[$i] -gt $max[$i]) { $max[$i] = $lc[$i] }
                }
            }
            $outFrom = $min; $outTo = $max
            $o = $fit.origin
            $outRot = @{ angle=$fit.angle; axis=$fit.axis; origin=@((Round3 $o[0]), (Round3 $o[1]), (Round3 $o[2])) }
        } else {
            $min = [double[]]([double]::PositiveInfinity, [double]::PositiveInfinity, [double]::PositiveInfinity)
            $max = [double[]]([double]::NegativeInfinity, [double]::NegativeInfinity, [double]::NegativeInfinity)
            foreach ($c in $corners) {
                for ($i = 0; $i -lt 3; $i++) {
                    if ($c[$i] -lt $min[$i]) { $min[$i] = $c[$i] }
                    if ($c[$i] -gt $max[$i]) { $max[$i] = $c[$i] }
                }
            }
            $outFrom = $min; $outTo = $max
        }
    }
    for ($i = 0; $i -lt 3; $i++) {
        if ($outFrom[$i] -gt $outTo[$i]) { $t = $outFrom[$i]; $outFrom[$i] = $outTo[$i]; $outTo[$i] = $t }
    }
    $facesIn = $el['faces']
    $faces = [ordered]@{}
    foreach ($fname in @('north','east','south','west','up','down')) {
        if (-not $facesIn -or -not $facesIn.ContainsKey($fname)) { continue }
        $f = $facesIn[$fname]
        if ($null -eq $f) { continue }
        if ($f.ContainsKey('texture') -and $null -eq $f['texture']) { continue }
        if (-not $f['uv']) { continue }
        $uv = $f['uv']
        $face = [ordered]@{
            uv = @((Round3 ($uv[0]*16/$TEX_W)), (Round3 ($uv[1]*16/$TEX_H)), (Round3 ($uv[2]*16/$TEX_W)), (Round3 ($uv[3]*16/$TEX_H)))
            texture = '#0'
        }
        if ($f.ContainsKey('rotation') -and $f['rotation']) { $face['rotation'] = [int]$f['rotation'] }
        $faces[$fname] = $face
    }
    if ($faces.Count -eq 0) { return $null }
    $out = [ordered]@{
        from = @((Round3 $outFrom[0]), (Round3 $outFrom[1]), (Round3 $outFrom[2]))
        to = @((Round3 $outTo[0]), (Round3 $outTo[1]), (Round3 $outTo[2]))
        faces = $faces
    }
    if ($outRot) {
        $out['rotation'] = [ordered]@{ angle = $outRot.angle; axis = $outRot.axis; origin = $outRot.origin }
    }
    if ([Math]::Abs($out.from[0]-$out.to[0]) -lt 1e-4 -and [Math]::Abs($out.from[1]-$out.to[1]) -lt 1e-4 -and [Math]::Abs($out.from[2]-$out.to[2]) -lt 1e-4) {
        return $null
    }
    return $out
}

$elements = New-Object System.Collections.Generic.List[object]
$failed = 0
foreach ($el in @($data['elements'])) {
    try {
        $c = Convert-Element $el
        if ($c) { $elements.Add($c) } else { $failed++ }
    } catch { $failed++ }
}
Write-Output "converted $($elements.Count) skipped $failed"

$model = [ordered]@{
    format_version = '1.21.1'
    credit = 'Converted from qbz191-2 Converted.bbmodel (Blockbench)'
    texture_size = @($TEX_W, $TEX_H)
    textures = [ordered]@{ '0' = 'qihai:item/mechanical_rifle'; particle = 'qihai:item/mechanical_rifle' }
    elements = $elements
    display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(5.25, -7.87, -1.28); translation = @(0.75, 1.1, -2.1); scale = @(0.45, 0.45, 0.45) }
        thirdperson_lefthand = [ordered]@{ rotation = @(0, 0, -55); translation = @(0, 0.6, -0.6); scale = @(0.45, 0.45, 0.45) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -10, 0); translation = @(-3.75, 4.5, 2.5); scale = @(0.55, 0.55, 0.55) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, -10, 0); translation = @(1, 3, 1); scale = @(0.55, 0.55, 0.55) }
        ground = [ordered]@{ translation = @(0, 3, 0); scale = @(0.35, 0.35, 0.35) }
        gui = [ordered]@{ rotation = @(30, -135, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        head = [ordered]@{ translation = @(0, 9, -17.5) }
        fixed = [ordered]@{ rotation = @(0, 90, 0); scale = @(0.45, 0.45, 0.45) }
    }
}
function To-JsonValue($v) {
    if ($null -eq $v) { return 'null' }
    if ($v -is [string]) {
        return '"' + (($v -replace '\\', '\\') -replace '"', '\"') + '"'
    }
    if ($v -is [bool]) { if ($v) { return 'true' } else { return 'false' } }
    if ($v -is [double] -or $v -is [float] -or $v -is [decimal] -or $v -is [int] -or $v -is [long]) {
        return ([double]$v).ToString([Globalization.CultureInfo]::InvariantCulture)
    }
    if ($v -is [System.Collections.IDictionary]) {
        $parts = New-Object System.Collections.Generic.List[string]
        foreach ($k in @($v.Keys)) {
            $parts.Add((To-JsonValue ([string]$k)) + ':' + (To-JsonValue $v[$k]))
        }
        return '{' + ($parts -join ',') + '}'
    }
    if ($v -is [System.Collections.IEnumerable]) {
        $parts = New-Object System.Collections.Generic.List[string]
        foreach ($item in $v) { $parts.Add((To-JsonValue $item)) }
        return '[' + ($parts -join ',') + ']'
    }
    return To-JsonValue ([string]$v)
}
New-Item -ItemType Directory -Force -Path (Split-Path $ModelPath) | Out-Null
$json = To-JsonValue $model
[IO.File]::WriteAllText($ModelPath, $json)
Write-Output "Wrote model $ModelPath $((Get-Item $ModelPath).Length)"
