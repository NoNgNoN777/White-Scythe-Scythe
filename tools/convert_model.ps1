# Converts Design #7 (white_scythe_07.bbmodel + white_scythe_07.png) into:
# 1. Remapped 64x64 texture (shaft_and_collars [0,0..16,16] moved to [0,32..16,48])
# 2. Glowmask texture (_glowmask.png) glowing ONLY on crystals, spikes, drift, wisps, and tip_blade
# 3. GeckoLib 1.12.0 .geo.json (15 animated bones under root)
# 4. GeckoLib .animation.json (idle, skill_slash, skill_judgment, crystal_reform)
# 5. Item display model (models/item/white_scythe.json with builtin/entity + display transforms)
# 6. Blockbench GeckoLib .bbmodel (models/white_scythe_07_geckolib.bbmodel) for previewing in Blockbench

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$srcBbmodel = "D:\minecraft\models\white_scythe_07\white_scythe_07.bbmodel"
$srcPng     = "D:\minecraft\models\white_scythe_07\white_scythe_07.png"
$repoRoot   = "D:\minecraft\White-Scythe-Scythe"

$resBase    = Join-Path $repoRoot "src\main\resources\assets\white_scythe"
$texDir     = Join-Path $resBase "textures\item"
$geoDir     = Join-Path $resBase "geo\item"
$animDir    = Join-Path $resBase "animations\item"
$modelDir   = Join-Path $resBase "models\item"
$bbOutDir   = Join-Path $repoRoot "models"

foreach ($dir in @($texDir, $geoDir, $animDir, $modelDir, $bbOutDir)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

# ------------------------------------------------------------------
# 1 & 2. Texture + Glowmask generation
# ------------------------------------------------------------------
$dstPng      = Join-Path $texDir "white_scythe_07.png"
$dstGlowPng  = Join-Path $texDir "white_scythe_07_glowmask.png"

$srcBmp = [System.Drawing.Bitmap]::FromFile($srcPng)
$outBmp = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$glowBmp = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)

for ($y = 0; $y -lt 64; $y++) {
    for ($x = 0; $x -lt 64; $x++) {
        $px = $srcBmp.GetPixel($x, $y)
        $outBmp.SetPixel($x, $y, $px)

        # Glowmask: keep ONLY crystal/blade tiles:
        #   Row 0 (y=0..15):  x=0..31  (hero_cube tiles [0,0..16,16] and [16,0..32,16])
        #   Row 1 (y=16..31): x=0..47  (spikes/wisps/tip_blade tiles)
        # Exclude shaft_and_collars tiles:
        #   [32,0..48,16], [48,0..64,16], and remapped [0,32..16,48]
        $isGlowTile = (($y -ge 0 -and $y -lt 16 -and $x -ge 0 -and $x -lt 32) -or
                       ($y -ge 16 -and $y -lt 32 -and $x -ge 0 -and $x -lt 48))
        if ($isGlowTile -and $px.A -gt 0) {
            $glowBmp.SetPixel($x, $y, $px)
        } else {
            $glowBmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0))
        }
    }
}

# Copy tile [0,0..16,16] into [0,32..16,48] on base texture for shaft_and_collars (non-glowing)
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $outBmp.SetPixel($x, $y + 32, $srcBmp.GetPixel($x, $y))
    }
}

$outBmp.Save($dstPng, [System.Drawing.Imaging.ImageFormat]::Png)
$glowBmp.Save($dstGlowPng, [System.Drawing.Imaging.ImageFormat]::Png)
$srcBmp.Dispose()
$outBmp.Dispose()
$glowBmp.Dispose()
Write-Host "Wrote texture & glowmask: $dstPng , $dstGlowPng"

# ------------------------------------------------------------------
# Helper: Round cleanly
# ------------------------------------------------------------------
function Round4([double]$v) {
    $rv = [math]::Round($v, 4)
    if ($rv -eq 0) { return 0 }
    return $rv
}

# ------------------------------------------------------------------
# 3. Parse source bbmodel and build GeckoLib .geo.json (1.12.0)
# ------------------------------------------------------------------
$bb = Get-Content -Raw $srcBbmodel | ConvertFrom-Json
$elemByUuid = @{}
foreach ($e in $bb.elements) { $elemByUuid[$e.uuid] = $e }

# Map east <-> west for Bedrock X-mirroring
$faceMap = @{
    "north" = "north"
    "south" = "south"
    "east"  = "west"
    "west"  = "east"
    "up"    = "up"
    "down"  = "down"
}

$bones = New-Object System.Collections.ArrayList

# Root bone at (0, 0, 0) — GeoItemRenderer translates by (0.5, 0.51, 0.5),
# and we align Y cleanly in WhiteScytheRenderer.preRender so item display matches java_block!
[void]$bones.Add([ordered]@{
    name  = "root"
    pivot = @(0, 0, 0)
})

foreach ($g in $bb.outliner) {
    $gName = $g.name
    $isShaft = ($gName -eq "shaft_and_collars")
    $gx = [double]$g.origin[0]
    $gy = [double]$g.origin[1]
    $gz = [double]$g.origin[2]

    # Bedrock 1.12.0 pivot (X shifted by -8 and negated; Z shifted by -8)
    $bonePivot = @( (Round4(-($gx - 8.0))), (Round4($gy)), (Round4($gz - 8.0)) )

    $cubes = New-Object System.Collections.ArrayList
    foreach ($cid in $g.children) {
        $e = $elemByUuid[$cid]
        $fx = [double]$e.from[0]; $fy = [double]$e.from[1]; $fz = [double]$e.from[2]
        $tx = [double]$e.to[0];   $ty = [double]$e.to[1];   $tz = [double]$e.to[2]

        $sx = Round4($tx - $fx)
        $sy = Round4($ty - $fy)
        $sz = Round4($tz - $fz)

        $origin = @( (Round4(-($tx - 8.0))), (Round4($fy)), (Round4($fz - 8.0)) )

        # Per-face UV (remapping shaft_and_collars [0,0..16,16] -> [0,32..16,48])
        $uvObj = [ordered]@{}
        foreach ($srcFace in @("north", "east", "south", "west", "up", "down")) {
            $dstFace = $faceMap[$srcFace]
            $fData = $e.faces.$srcFace
            if ($null -ne $fData) {
                $u1 = [double]$fData.uv[0]
                $v1 = [double]$fData.uv[1]
                $u2 = [double]$fData.uv[2]
                $v2 = [double]$fData.uv[3]
                if ($isShaft -and $u1 -eq 0 -and $v1 -eq 0 -and $u2 -eq 16 -and $v2 -eq 16) {
                    $v1 = 32
                    $v2 = 48
                }
                $uvObj[$dstFace] = [ordered]@{
                    uv      = @( (Round4($u1)), (Round4($v1)) )
                    uv_size = @( (Round4($u2 - $u1)), (Round4($v2 - $v1)) )
                }
            }
        }

        $cube = [ordered]@{
            origin = $origin
            size   = @($sx, $sy, $sz)
            uv     = $uvObj
        }

        if ($null -ne $e.rotation) {
            $rx = [double]$e.rotation[0]
            $ry = [double]$e.rotation[1]
            $rz = [double]$e.rotation[2]
            if ($rx -ne 0 -or $ry -ne 0 -or $rz -ne 0) {
                $ox = [double]$e.origin[0]
                $oy = [double]$e.origin[1]
                $oz = [double]$e.origin[2]
                $cube["pivot"]    = @( (Round4(-($ox - 8.0))), (Round4($oy)), (Round4($oz - 8.0)) )
                $cube["rotation"] = @( (Round4(-$rx)), (Round4(-$ry)), (Round4($rz)) )
            }
        }

        [void]$cubes.Add($cube)
    }

    $bone = [ordered]@{
        name   = $gName
        parent = "root"
        pivot  = $bonePivot
        cubes  = $cubes
    }
    [void]$bones.Add($bone)
}

$geoDoc = [ordered]@{
    format_version = "1.12.0"
    "minecraft:geometry" = @(
        [ordered]@{
            description = [ordered]@{
                identifier            = "geometry.white_scythe_07"
                texture_width         = 64
                texture_height        = 64
                visible_bounds_width  = 4
                visible_bounds_height = 4
                visible_bounds_offset = @(0, 1.0, 0)
            }
            bones = $bones
        }
    )
}

$geoPath = Join-Path $geoDir "white_scythe_07.geo.json"
$geoJson = $geoDoc | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($geoPath, $geoJson, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote geo model: $geoPath ($($bones.Count) bones)"

# ------------------------------------------------------------------
# 4. GeckoLib Animations (idle, skill_slash, skill_judgment, crystal_reform)
# ------------------------------------------------------------------
$animDoc = [ordered]@{
    format_version = "1.8.0"
    animations = [ordered]@{
        "idle" = [ordered]@{
            loop = $true
            animation_length = 4.0
            bones = [ordered]@{
                "hero_cube_1_shoulder" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90) * 0.45", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 20) * 6", "query.anim_time * 45", "math.cos(query.anim_time * 90) * 5")
                }
                "hero_cube_2_upper" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 55) * 0.55", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 40) * 7", "-query.anim_time * 55", "math.sin(query.anim_time * 90 + 30) * 6")
                }
                "hero_cube_3_mid" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 110) * 0.6", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 90) * 8", "query.anim_time * 65", "math.cos(query.anim_time * 90 + 60) * 7")
                }
                "hero_cube_4_lower" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 165) * 0.65", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 140) * 9", "-query.anim_time * 75", "math.sin(query.anim_time * 90 + 120) * 8")
                }
                "hero_cube_5_tip" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 220) * 0.7", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 200) * 10", "query.anim_time * 90", "math.cos(query.anim_time * 90 + 180) * 9")
                }
                "hero_cube_top" = [ordered]@{
                    position = @("math.cos(query.anim_time * 90 + 45) * 0.25", "math.sin(query.anim_time * 90 + 80) * 0.65", 0)
                    rotation = @("math.sin(query.anim_time * 90) * 12", "query.anim_time * 80", "math.cos(query.anim_time * 90) * 10")
                }
                "hero_cube_under" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 150) * 0.2", "math.sin(query.anim_time * 90 + 260) * 0.5", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 70) * 10", "-query.anim_time * 85", "math.sin(query.anim_time * 90 + 90) * 10")
                }
                "spike_upper_right" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 30) * 0.25", "math.sin(query.anim_time * 90 + 30) * 0.35", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 30) * 3.5")
                }
                "spike_mid_right" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 100) * 0.3", "math.cos(query.anim_time * 90 + 100) * 0.25", 0)
                    rotation = @(0, 0, "math.cos(query.anim_time * 90 + 100) * 4")
                }
                "drift_lower_right" = [ordered]@{
                    position = @("math.cos(query.anim_time * 90 + 170) * 0.3", "math.sin(query.anim_time * 90 + 170) * 0.4", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 170) * 5")
                }
                "wisp_top_arc" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 130) * 0.45", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 130) * 4")
                }
                "wisp_inner_arc" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 210) * 0.4", 0)
                    rotation = @(0, 0, "math.cos(query.anim_time * 90 + 210) * 4.5")
                }
                "wisp_outer_left" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 280) * 0.25", "math.cos(query.anim_time * 90 + 280) * 0.45", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 280) * 5")
                }
                "tip_blade" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 320) * 0.22", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 320) * 2")
                }
            }
        }
        "skill_slash" = [ordered]@{
            loop = $false
            animation_length = 0.55
            bones = [ordered]@{
                "hero_cube_1_shoulder" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(-1.0, 1.4, 0.5); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(15, 220, -18); "0.55" = @(0, 360, 0) }
                }
                "hero_cube_2_upper" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(0.6, 1.8, -0.6); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(-18, -240, 20); "0.55" = @(0, -360, 0) }
                }
                "hero_cube_3_mid" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(1.5, 1.6, 0.7); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(22, 260, 16); "0.55" = @(0, 360, 0) }
                }
                "hero_cube_4_lower" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(2.1, 0.9, -0.7); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(-20, -280, -20); "0.55" = @(0, -360, 0) }
                }
                "hero_cube_5_tip" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(2.6, 0.2, 0.6); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(25, 300, 24); "0.55" = @(0, 360, 0) }
                }
                "hero_cube_top" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(0.2, 2.4, 0); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(30, 270, 0); "0.55" = @(0, 360, 0) }
                }
                "hero_cube_under" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(0.4, -1.6, 0); "0.55" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.25" = @(-30, -270, 0); "0.55" = @(0, -360, 0) }
                }
                "spike_upper_right" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(-1.8, 1.8, 0); "0.55" = @(0, 0, 0) }
                }
                "spike_mid_right" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(-2.0, 0.6, 0); "0.55" = @(0, 0, 0) }
                }
                "tip_blade" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.18" = @(1.6, -1.0, 0); "0.55" = @(0, 0, 0) }
                }
            }
        }
        "skill_judgment" = [ordered]@{
            loop = $false
            animation_length = 1.1
            bones = [ordered]@{
                "hero_cube_1_shoulder" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.3" = @(-2.2, 2.4, 1.2); "0.7" = @(-2.6, 2.8, 1.5); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(30, 540, -30); "1.1" = @(0, 720, 0) }
                    scale    = [ordered]@{ "0.0" = @(1, 1, 1); "0.45" = @(1.22, 1.22, 1.22); "1.1" = @(1, 1, 1) }
                }
                "hero_cube_2_upper" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.3" = @(1.2, 3.0, -1.4); "0.7" = @(1.6, 3.4, -1.6); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(-35, -540, 35); "1.1" = @(0, -720, 0) }
                    scale    = [ordered]@{ "0.0" = @(1, 1, 1); "0.45" = @(1.22, 1.22, 1.22); "1.1" = @(1, 1, 1) }
                }
                "hero_cube_3_mid" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.3" = @(2.8, 2.4, 1.4); "0.7" = @(3.2, 2.8, 1.6); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(40, 600, 25); "1.1" = @(0, 720, 0) }
                    scale    = [ordered]@{ "0.0" = @(1, 1, 1); "0.45" = @(1.25, 1.25, 1.25); "1.1" = @(1, 1, 1) }
                }
                "hero_cube_4_lower" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.3" = @(3.4, 1.2, -1.3); "0.7" = @(3.8, 1.4, -1.5); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(-40, -600, -30); "1.1" = @(0, -720, 0) }
                    scale    = [ordered]@{ "0.0" = @(1, 1, 1); "0.45" = @(1.25, 1.25, 1.25); "1.1" = @(1, 1, 1) }
                }
                "hero_cube_5_tip" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.3" = @(4.0, -0.4, 1.2); "0.7" = @(4.4, -0.6, 1.4); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(45, 660, 35); "1.1" = @(0, 720, 0) }
                    scale    = [ordered]@{ "0.0" = @(1, 1, 1); "0.45" = @(1.28, 1.28, 1.28); "1.1" = @(1, 1, 1) }
                }
                "hero_cube_top" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(0, 4.2, 0); "0.75" = @(0, 4.6, 0); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(45, 600, 0); "1.1" = @(0, 720, 0) }
                }
                "hero_cube_under" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(0.6, -2.8, 0); "0.75" = @(0.8, -3.2, 0); "1.1" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.55" = @(-45, -600, 0); "1.1" = @(0, -720, 0) }
                }
                "spike_upper_right" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(-3.0, 3.0, 0); "0.75" = @(-3.4, 3.4, 0); "1.1" = @(0, 0, 0) }
                }
                "spike_mid_right" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(-3.4, 1.0, 0); "0.75" = @(-3.8, 1.2, 0); "1.1" = @(0, 0, 0) }
                }
                "drift_lower_right" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(-2.6, -1.6, 0); "0.75" = @(-3.0, -1.8, 0); "1.1" = @(0, 0, 0) }
                }
                "wisp_top_arc" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(1.4, 3.2, 0); "0.75" = @(1.6, 3.6, 0); "1.1" = @(0, 0, 0) }
                }
                "wisp_inner_arc" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(1.4, -2.0, 0); "0.75" = @(1.6, -2.4, 0); "1.1" = @(0, 0, 0) }
                }
                "wisp_outer_left" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(3.6, 1.2, 0); "0.75" = @(4.0, 1.4, 0); "1.1" = @(0, 0, 0) }
                }
                "tip_blade" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.35" = @(2.8, -2.2, 0); "0.75" = @(3.2, -2.6, 0); "1.1" = @(0, 0, 0) }
                }
            }
        }
        "crystal_reform" = [ordered]@{
            loop = $false
            animation_length = 0.45
            bones = [ordered]@{
                "hero_cube_1_shoulder" = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.3" = @(1.18, 1.18, 1.18); "0.45" = @(1, 1, 1) } }
                "hero_cube_2_upper"    = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.3" = @(1.18, 1.18, 1.18); "0.45" = @(1, 1, 1) } }
                "hero_cube_3_mid"      = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.3" = @(1.18, 1.18, 1.18); "0.45" = @(1, 1, 1) } }
                "hero_cube_4_lower"    = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.3" = @(1.18, 1.18, 1.18); "0.45" = @(1, 1, 1) } }
                "hero_cube_5_tip"      = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.3" = @(1.18, 1.18, 1.18); "0.45" = @(1, 1, 1) } }
            }
        }
        "parry_stance" = [ordered]@{
            loop = $false
            animation_length = 0.45
            bones = [ordered]@{
                "root" = [ordered]@{
                    position = [ordered]@{ "0.0" = @(0, 0, 0); "0.08" = @(-2.0, 2.0, -2.5); "0.35" = @(-2.0, 2.0, -2.5); "0.45" = @(0, 0, 0) }
                    rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.08" = @(18, 25, 58); "0.35" = @(18, 25, 58); "0.45" = @(0, 0, 0) }
                }
                "hero_cube_1_shoulder" = [ordered]@{ rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.2" = @(0, 180, 0); "0.45" = @(0, 360, 0) } }
                "hero_cube_2_upper"    = [ordered]@{ rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.2" = @(0, -180, 0); "0.45" = @(0, -360, 0) } }
                "hero_cube_3_mid"      = [ordered]@{ rotation = [ordered]@{ "0.0" = @(0, 0, 0); "0.2" = @(0, 180, 0); "0.45" = @(0, 360, 0) } }
            }
        }
    }
}

$animPath = Join-Path $animDir "white_scythe_07.animation.json"
$animJson = $animDoc | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($animPath, $animJson, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote animations: $animPath"

# ------------------------------------------------------------------
# 5. Item display model (builtin/entity + display transforms)
# ------------------------------------------------------------------
$itemModelDoc = [ordered]@{
    parent  = "builtin/entity"
    display = $bb.display
}
$itemModelPath = Join-Path $modelDir "white_scythe.json"
$itemModelJson = $itemModelDoc | ConvertTo-Json -Depth 8
[System.IO.File]::WriteAllText($itemModelPath, $itemModelJson, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote item display model: $itemModelPath"

# ------------------------------------------------------------------
# 6. Blockbench GeckoLib .bbmodel (for preview & playing animations in Blockbench)
# ------------------------------------------------------------------
$pngBytes = [System.IO.File]::ReadAllBytes($dstPng)
$pngB64   = "data:image/png;base64," + [System.Convert]::ToBase64String($pngBytes)

$bbElements = New-Object System.Collections.ArrayList
$bbGroups   = New-Object System.Collections.ArrayList
$rootChildIds = New-Object System.Collections.ArrayList

foreach ($g in $bb.outliner) {
    $isShaft = ($g.name -eq "shaft_and_collars")
    $gUuid = $g.uuid
    [void]$rootChildIds.Add($gUuid)
    $childIds = New-Object System.Collections.ArrayList

    foreach ($cid in $g.children) {
        $e = $elemByUuid[$cid]
        [void]$childIds.Add($e.uuid)

        $facesObj = [ordered]@{}
        foreach ($fn in @("north", "east", "south", "west", "up", "down")) {
            $fd = $e.faces.$fn
            $u1 = [double]$fd.uv[0]; $v1 = [double]$fd.uv[1]; $u2 = [double]$fd.uv[2]; $v2 = [double]$fd.uv[3]
            if ($isShaft -and $u1 -eq 0 -and $v1 -eq 0 -and $u2 -eq 16 -and $v2 -eq 16) {
                $v1 = 32; $v2 = 48
            }
            $facesObj[$fn] = [ordered]@{
                uv      = @($u1, $v1, $u2, $v2)
                texture = 0
            }
        }

        $elObj = [ordered]@{
            name    = $e.name
            box_uv  = $false
            rescale = $false
            locked  = $false
            from    = @( (Round4([double]$e.from[0] - 8.0)), (Round4([double]$e.from[1])), (Round4([double]$e.from[2] - 8.0)) )
            to      = @( (Round4([double]$e.to[0] - 8.0)),   (Round4([double]$e.to[1])),   (Round4([double]$e.to[2] - 8.0)) )
            autouv  = 0
            color   = $e.color
            origin  = @( (Round4([double]$e.origin[0] - 8.0)), (Round4([double]$e.origin[1])), (Round4([double]$e.origin[2] - 8.0)) )
            faces   = $facesObj
            type    = "cube"
            uuid    = $e.uuid
        }
        if ($null -ne $e.rotation) {
            $elObj["rotation"] = $e.rotation
        }
        [void]$bbElements.Add($elObj)
    }

    [void]$bbGroups.Add([ordered]@{
        name        = $g.name
        origin      = @( (Round4([double]$g.origin[0] - 8.0)), (Round4([double]$g.origin[1])), (Round4([double]$g.origin[2] - 8.0)) )
        color       = 0
        uuid        = $gUuid
        export      = $true
        mirror_uv   = $false
        isOpen      = $false
        locked      = $false
        visibility  = $true
        autouv      = 0
        children    = $childIds
    })
}

# Build Blockbench animator entries for idle animation (keyframe preview)
$idleAnimators = [ordered]@{}
foreach ($g in $bbGroups) {
    $gn = $g.name
    if ($animDoc.animations.idle.bones.Contains($gn)) {
        $bAnim = $animDoc.animations.idle.bones[$gn]
        $kfs = New-Object System.Collections.ArrayList
        if ($bAnim.Contains("position")) {
            [void]$kfs.Add([ordered]@{
                channel       = "position"
                data_points   = @( [ordered]@{ x = "$($bAnim.position[0])"; y = "$($bAnim.position[1])"; z = "$($bAnim.position[2])" } )
                uuid          = [guid]::NewGuid().ToString()
                time          = 0
                color         = -1
                interpolation = "linear"
            })
        }
        if ($bAnim.Contains("rotation")) {
            [void]$kfs.Add([ordered]@{
                channel       = "rotation"
                data_points   = @( [ordered]@{ x = "$($bAnim.rotation[0])"; y = "$($bAnim.rotation[1])"; z = "$($bAnim.rotation[2])" } )
                uuid          = [guid]::NewGuid().ToString()
                time          = 0
                color         = -1
                interpolation = "linear"
            })
        }
        $idleAnimators[$g.uuid] = [ordered]@{
            name      = $gn
            type      = "bone"
            keyframes = $kfs
        }
    }
}

$geoBbDoc = [ordered]@{
    meta = [ordered]@{
        format_version = "4.10"
        model_format   = "geckolib_model"
        box_uv         = $false
    }
    name                  = "white_scythe_07"
    model_identifier      = "geometry.white_scythe_07"
    visible_box           = @(4, 4, 0)
    variable_placeholders = ""
    variable_placeholder_buttons = @()
    timeline_setups       = @()
    unhandled_root_fields = @{}
    resolution            = [ordered]@{ width = 64; height = 64 }
    elements              = $bbElements
    outliner              = @(
        [ordered]@{
            name       = "root"
            origin     = @(0, 0, 0)
            color      = 0
            uuid       = "00000000-0000-4000-8000-000000000001"
            export     = $true
            mirror_uv  = $false
            isOpen     = $true
            locked     = $false
            visibility = $true
            autouv     = 0
            children   = $bbGroups
        }
    )
    textures = @(
        [ordered]@{
            path          = "white_scythe_07.png"
            name          = "white_scythe_07.png"
            folder        = "item"
            namespace     = "white_scythe"
            id            = "0"
            width         = 64
            height        = 64
            uv_width      = 64
            uv_height     = 64
            particle      = $true
            use_as_default = $true
            layers_enabled = $false
            sync_to_project = ""
            render_mode   = "default"
            render_sides  = "auto"
            frame_time    = 1
            frame_order_type = "loop"
            frame_order   = ""
            frame_interpolate = $false
            visible       = $true
            internal      = $true
            saved         = $true
            uuid          = "00000000-0000-4000-8000-000000000002"
            source        = $pngB64
        }
    )
    display    = $bb.display
    animations = @(
        [ordered]@{
            uuid      = "00000000-0000-4000-8000-000000000010"
            name      = "idle"
            loop      = "loop"
            override  = $false
            length    = 4.0
            snapping  = 24
            selected  = $true
            anim_time_update = ""
            blend_weight = ""
            start_delay  = ""
            loop_delay   = ""
            animators = $idleAnimators
        }
    )
}

$geoBbPath = Join-Path $bbOutDir "white_scythe_07_geckolib.bbmodel"
$geoBbJson = $geoBbDoc | ConvertTo-Json -Depth 15
[System.IO.File]::WriteAllText($geoBbPath, $geoBbJson, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote Blockbench GeckoLib model: $geoBbPath"
