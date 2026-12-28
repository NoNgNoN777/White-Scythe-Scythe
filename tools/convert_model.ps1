# Builds the game files of the three White Scythe models from their Blockbench sources in -SourceDir:
#   white_scythe_dormant.bbmodel        Tier 1: sealed frost-steel blade, no glowmask
#   white_scythe_07.bbmodel             Tier 2: Design #7 with floating crystals
#   white_scythe_transcendent.bbmodel   Tier 3: Design #7 plus halo, wing arc, core, fins and gilded collars
# For each tier it writes textures/item/*.png (+ _glowmask.png), geo/item/*.geo.json,
# animations/item/*.animation.json, models/item/*.json and a Blockbench preview in models/.
#
# Usage: powershell -File tools/convert_model.ps1 [-SourceDir <folder with the three .bbmodel files and textures>]
param(
    [string]$SourceDir = (Join-Path $PSScriptRoot "..\..\models\white_scythe_07"),
    [string]$RepoRoot  = (Join-Path $PSScriptRoot "..")
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$SourceDir = (Resolve-Path $SourceDir).Path
$RepoRoot  = (Resolve-Path $RepoRoot).Path
$srcBbmodel = Join-Path $SourceDir "white_scythe_07.bbmodel"
$srcPng     = Join-Path $SourceDir "white_scythe_07.png"

$resBase    = Join-Path $RepoRoot "src\main\resources\assets\white_scythe"
$texDir     = Join-Path $resBase "textures\item"
$geoDir     = Join-Path $resBase "geo\item"
$animDir    = Join-Path $resBase "animations\item"
$modelDir   = Join-Path $resBase "models\item"
$bbOutDir   = Join-Path $RepoRoot "models"

foreach ($dir in @($texDir, $geoDir, $animDir, $modelDir, $bbOutDir)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

# ------------------------------------------------------------------
# Helpers
# ------------------------------------------------------------------
function Round4([double]$v) {
    $rv = [math]::Round($v, 4)
    if ($rv -eq 0) { return 0 }
    return $rv
}

# Same name, same id: running the tool twice gives the same files
function New-StableId([string]$name) {
    $md5 = [System.Security.Cryptography.MD5]::Create()
    $hash = $md5.ComputeHash([System.Text.Encoding]::UTF8.GetBytes("white_scythe/" + $name))
    return (New-Object System.Guid (,$hash)).ToString()
}

function Write-Json([string]$path, $doc, [int]$depth) {
    [System.IO.File]::WriteAllText($path, ($doc | ConvertTo-Json -Depth $depth), (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $path"
}

# ------------------------------------------------------------------
# Textures: 64x64 sheet of 16x16 tiles, addressed by the tile's top-left corner
#   [0,0] crystal  [16,0] cyan crystal  [32,0] shaft  [48,0] lips
#   [0,16] [16,16] [32,16] shards       [48,16] Tier 3 azure
#   [0,32] collars (copy of [0,0] that does not glow)  [16,32] Tier 3 wing blades
# ------------------------------------------------------------------
$srcBmp = [System.Drawing.Bitmap]::FromFile($srcPng)

function New-Sheet {
    return New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
}

function Copy-Tile($bmp, [int]$sx, [int]$sy, [int]$dx, [int]$dy) {
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $bmp.SetPixel($dx + $x, $dy + $y, $srcBmp.GetPixel($sx + $x, $sy + $y)) } }
}

# The glowmask keeps only the tiles that shine
function Save-Texture($bmp, [string]$name, $glowTiles) {
    $path = Join-Path $texDir "$name.png"
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Host "Wrote $path"
    if ($glowTiles) {
        $glow = New-Sheet
        foreach ($t in $glowTiles) {
            for ($y = $t[1]; $y -lt $t[1] + 16; $y++) { for ($x = $t[0]; $x -lt $t[0] + 16; $x++) { $glow.SetPixel($x, $y, $bmp.GetPixel($x, $y)) } }
        }
        $glowPath = Join-Path $texDir ($name + "_glowmask.png")
        $glow.Save($glowPath, [System.Drawing.Imaging.ImageFormat]::Png)
        $glow.Dispose()
        Write-Host "Wrote $glowPath"
    }
    $bmp.Dispose()
}

$glow07 = @(@(0, 0), @(16, 0), @(0, 16), @(16, 16), @(32, 16))
$allTiles = @(@(0, 0), @(16, 0), @(32, 0), @(48, 0), @(0, 16), @(16, 16), @(32, 16))

# Tier 2
$sheet = New-Sheet
foreach ($t in $allTiles) { Copy-Tile $sheet $t[0] $t[1] $t[0] $t[1] }
Copy-Tile $sheet 0 0 0 32
Save-Texture $sheet "white_scythe_07" $glow07

$srcBmp.Dispose()

# Tiers 1 and 3 come with finished sheets. Tier 1 does not glow, so its empty glowmask is left out.
foreach ($file in @("white_scythe_dormant.png", "white_scythe_transcendent.png", "white_scythe_transcendent_glowmask.png")) {
    Copy-Item (Join-Path $SourceDir $file) (Join-Path $texDir $file) -Force
    Write-Host "Wrote $(Join-Path $texDir $file)"
}

# ------------------------------------------------------------------
# Source models
# ------------------------------------------------------------------
$bb = Get-Content -Raw -Encoding UTF8 $srcBbmodel | ConvertFrom-Json

# A tier is a list of bones: name, parent, pivot and cubes, all in Blockbench coordinates centred on the shaft.
# Design #7 is a java_block project, centred on (8, 8); the other two are GeckoLib projects, centred on (0, 0).
function Read-Bones($model, [double]$center) {
    $elemByUuid = @{}
    foreach ($e in $model.elements) { $elemByUuid[$e.uuid] = $e }
    $groups = @($model.outliner)
    if ($groups.Count -eq 1 -and $groups[0].name -eq "root") { $groups = @($groups[0].children) }
    $list = New-Object System.Collections.ArrayList
    foreach ($g in $groups) {
        $cubes = New-Object System.Collections.ArrayList
        foreach ($cid in $g.children) {
            $e = $elemByUuid[$cid]
            $uv = $e.faces.north.uv
            $tile = @([int]$uv[0], [int]$uv[1])
            $rot = @(0, 0, 0)
            if ($null -ne $e.rotation) { $rot = @($e.rotation) }
            # Collars share the crystal tile in Design #7; give them the copy that does not glow
            if ($g.name -eq "shaft_and_collars" -and $tile[0] -eq 0 -and $tile[1] -eq 0) { $tile = @(0, 32) }
            [void]$cubes.Add([pscustomobject]@{
                name = $e.name; uuid = $e.uuid; color = $e.color; tile = $tile; rotation = $rot; hasRotation = ($null -ne $e.rotation)
                from = @(([double]$e.from[0] - $center), [double]$e.from[1], ([double]$e.from[2] - $center))
                to   = @(([double]$e.to[0] - $center), [double]$e.to[1], ([double]$e.to[2] - $center))
                origin = @(([double]$e.origin[0] - $center), [double]$e.origin[1], ([double]$e.origin[2] - $center))
            })
        }
        [void]$list.Add([pscustomobject]@{
            name = $g.name; parent = "root"; uuid = $g.uuid; cubes = $cubes
            pivot = @(([double]$g.origin[0] - $center), [double]$g.origin[1], ([double]$g.origin[2] - $center))
        })
    }
    return ,$list
}

function Read-Source([string]$file) { return (Get-Content -Raw -Encoding UTF8 (Join-Path $SourceDir $file) | ConvertFrom-Json) }

$bones07      = Read-Bones $bb 8.0
$dormant      = Read-Bones (Read-Source "white_scythe_dormant.bbmodel") 0.0
$transcendent = Read-Bones (Read-Source "white_scythe_transcendent.bbmodel") 0.0

# ------------------------------------------------------------------
# Animations. Every looping spin ends on a whole turn after 16 s, so the loop has no visible jump.
# ------------------------------------------------------------------
$animDoc = [ordered]@{
    format_version = "1.8.0"
    animations = [ordered]@{
        "idle" = [ordered]@{
            loop = $true
            animation_length = 16.0
            bones = [ordered]@{
                "hero_cube_1_shoulder" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90) * 0.45 + math.sin(query.anim_time * 67.5 + 77) * 0.16", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 20) * 6", "query.anim_time * 45", "math.cos(query.anim_time * 90) * 5")
                }
                "hero_cube_2_upper" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 55) * 0.55 + math.sin(query.anim_time * 45 + 154) * 0.19", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 40) * 7", "-query.anim_time * 45", "math.sin(query.anim_time * 90 + 30) * 6")
                }
                "hero_cube_3_mid" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 110) * 0.6 + math.sin(query.anim_time * 112.5 + 231) * 0.21", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 90) * 8", "query.anim_time * 67.5", "math.cos(query.anim_time * 90 + 60) * 7")
                }
                "hero_cube_4_lower" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 165) * 0.65 + math.sin(query.anim_time * 22.5 + 308) * 0.23", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 140) * 9", "-query.anim_time * 67.5", "math.sin(query.anim_time * 90 + 120) * 8")
                }
                "hero_cube_5_tip" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 220) * 0.7 + math.sin(query.anim_time * 67.5 + 25) * 0.24", 0)
                    rotation = @("math.sin(query.anim_time * 90 + 200) * 10", "query.anim_time * 90", "math.cos(query.anim_time * 90 + 180) * 9")
                }
                "hero_cube_top" = [ordered]@{
                    position = @("math.cos(query.anim_time * 90 + 45) * 0.25 + math.sin(query.anim_time * 45 + 102) * 0.09", "math.sin(query.anim_time * 90 + 80) * 0.65 + math.sin(query.anim_time * 112.5 + 179) * 0.23", 0)
                    rotation = @("math.sin(query.anim_time * 90) * 12", "query.anim_time * 90", "math.cos(query.anim_time * 90) * 10")
                }
                "hero_cube_under" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 150) * 0.2 + math.sin(query.anim_time * 22.5 + 256) * 0.07", "math.sin(query.anim_time * 90 + 260) * 0.5 + math.sin(query.anim_time * 67.5 + 333) * 0.17", 0)
                    rotation = @("math.cos(query.anim_time * 90 + 70) * 10", "-query.anim_time * 90", "math.sin(query.anim_time * 90 + 90) * 10")
                }
                "spike_upper_right" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 30) * 0.25 + math.sin(query.anim_time * 45 + 50) * 0.09", "math.sin(query.anim_time * 90 + 30) * 0.35 + math.sin(query.anim_time * 112.5 + 127) * 0.12", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 30) * 3.5")
                }
                "spike_mid_right" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 100) * 0.3 + math.sin(query.anim_time * 22.5 + 204) * 0.10", "math.cos(query.anim_time * 90 + 100) * 0.25 + math.sin(query.anim_time * 67.5 + 281) * 0.09", 0)
                    rotation = @(0, 0, "math.cos(query.anim_time * 90 + 100) * 4")
                }
                "drift_lower_right" = [ordered]@{
                    position = @("math.cos(query.anim_time * 90 + 170) * 0.3 + math.sin(query.anim_time * 45 + 358) * 0.10", "math.sin(query.anim_time * 90 + 170) * 0.4 + math.sin(query.anim_time * 112.5 + 75) * 0.14", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 170) * 5")
                }
                "wisp_top_arc" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 130) * 0.45 + math.sin(query.anim_time * 22.5 + 152) * 0.16", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 130) * 4")
                }
                "wisp_inner_arc" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 210) * 0.4 + math.sin(query.anim_time * 67.5 + 229) * 0.14", 0)
                    rotation = @(0, 0, "math.cos(query.anim_time * 90 + 210) * 4.5")
                }
                "wisp_outer_left" = [ordered]@{
                    position = @("math.sin(query.anim_time * 90 + 280) * 0.25 + math.sin(query.anim_time * 45 + 306) * 0.09", "math.cos(query.anim_time * 90 + 280) * 0.45 + math.sin(query.anim_time * 112.5 + 23) * 0.16", 0)
                    rotation = @(0, 0, "math.sin(query.anim_time * 90 + 280) * 5")
                }
                "tip_blade" = [ordered]@{
                    position = @(0, "math.sin(query.anim_time * 90 + 320) * 0.22 + math.sin(query.anim_time * 22.5 + 100) * 0.08", 0)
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


# Tier 1 is one solid piece: only the two crystals nearest the point stir, and only they can leave the blade
$still = @(0, 0, 0); $full = @(1, 1, 1)
$pulse = [ordered]@{ scale = [ordered]@{ "0.0" = $full; "0.3" = @(1.15, 1.15, 1.15); "0.6" = $full } }
$grow  = [ordered]@{ scale = [ordered]@{ "0.0" = @(0.2, 0.2, 0.2); "0.28" = @(1.15, 1.15, 1.15); "0.4" = $full } }
$animDormant = [ordered]@{
    format_version = "1.8.0"
    animations = [ordered]@{
        "idle" = [ordered]@{ loop = $true; animation_length = 16.0; bones = [ordered]@{
            "hero_cube_4_lower" = [ordered]@{ position = @(0, "math.sin(query.anim_time * 90) * 0.12", 0) }
            "hero_cube_5_tip"   = [ordered]@{ position = @(0, "math.sin(query.anim_time * 67.5 + 90) * 0.15", 0) }
        } }
        "skill_slash" = [ordered]@{ loop = $false; animation_length = 0.45; bones = [ordered]@{
            "hero_cube_4_lower" = [ordered]@{ rotation = [ordered]@{ "0.0" = $still; "0.2" = @(0, 180, 0); "0.45" = @(0, 360, 0) } }
            "hero_cube_5_tip"   = [ordered]@{ rotation = [ordered]@{ "0.0" = $still; "0.2" = @(0, -180, 0); "0.45" = @(0, -360, 0) } }
        } }
        "skill_judgment" = [ordered]@{ loop = $false; animation_length = 0.6; bones = [ordered]@{ "hero_cube_4_lower" = $pulse; "hero_cube_5_tip" = $pulse } }
        "crystal_reform" = [ordered]@{ loop = $false; animation_length = 0.4; bones = [ordered]@{ "hero_cube_4_lower" = $grow; "hero_cube_5_tip" = $grow } }
        "parry_stance" = [ordered]@{ loop = $false; animation_length = 0.45; bones = [ordered]@{ "root" = $animDoc.animations["parry_stance"].bones["root"] } }
    }
}

# Tier 3 keeps every Design #7 animation and adds its own bones to each of them
$animTranscendent = [ordered]@{ format_version = "1.8.0"; animations = [ordered]@{} }
foreach ($name in $animDoc.animations.Keys) {
    $src = $animDoc.animations[$name]
    $copy = [ordered]@{ loop = $src.loop; animation_length = $src.animation_length; bones = [ordered]@{} }
    foreach ($b in $src.bones.Keys) { $copy.bones[$b] = $src.bones[$b] }
    $animTranscendent.animations[$name] = $copy
}
$idle = $animTranscendent.animations["idle"].bones
$idle["transcendent_halo"] = [ordered]@{
    position = @(0, "math.sin(query.anim_time * 67.5 + 70) * 0.3", 0)
    rotation = @("math.sin(query.anim_time * 45) * 6", "math.sin(query.anim_time * 67.5 + 50) * 6", "query.anim_time * 45")
}
$idle["transcendent_wing_arc"] = [ordered]@{
    position = @(0, "math.sin(query.anim_time * 90 + 40) * 0.42 + math.sin(query.anim_time * 22.5 + 61) * 0.2", 0)
    rotation = @(0, "math.sin(query.anim_time * 45 + 47) * 5", "math.sin(query.anim_time * 67.5 + 40) * 3")
}
$idle["transcendent_core"] = [ordered]@{
    position = @("math.sin(query.anim_time * 45 + 200) * 0.2", "math.sin(query.anim_time * 112.5) * 0.45", 0)
    rotation = @("query.anim_time * 45", "query.anim_time * 90", "math.sin(query.anim_time * 90) * 15")
}
$idle["transcendent_fins"] = [ordered]@{ position = @(0, "math.sin(query.anim_time * 90 + 320) * 0.22 + math.sin(query.anim_time * 22.5 + 100) * 0.08", 0) }

$slash = $animTranscendent.animations["skill_slash"].bones
$slash["transcendent_halo"] = [ordered]@{
    rotation = [ordered]@{ "0.0" = $still; "0.25" = @(0, 0, 220); "0.55" = @(0, 0, 360) }
    scale    = [ordered]@{ "0.0" = $full; "0.2" = @(1.2, 1.2, 1.2); "0.55" = $full }
}
$slash["transcendent_core"] = [ordered]@{ scale = [ordered]@{ "0.0" = $full; "0.2" = @(1.35, 1.35, 1.35); "0.55" = $full } }
$slash["transcendent_wing_arc"] = [ordered]@{ position = [ordered]@{ "0.0" = $still; "0.22" = @(0, 1.1, 0); "0.55" = $still } }
$slash["transcendent_fins"] = [ordered]@{ position = $slash["tip_blade"].position }
$judgment = $animTranscendent.animations["skill_judgment"].bones
$judgment["transcendent_halo"] = [ordered]@{
    rotation = [ordered]@{ "0.0" = $still; "0.55" = @(0, 0, 540); "1.1" = @(0, 0, 720) }
    scale    = [ordered]@{ "0.0" = $full; "0.45" = @(1.4, 1.4, 1.4); "1.1" = $full }
}
$judgment["transcendent_wing_arc"] = [ordered]@{
    position = [ordered]@{ "0.0" = $still; "0.35" = @(0, 3.2, 0); "0.75" = @(0, 3.6, 0); "1.1" = $still }
    scale    = [ordered]@{ "0.0" = $full; "0.45" = @(1.22, 1.22, 1.22); "1.1" = $full }
}
$judgment["transcendent_core"] = [ordered]@{
    rotation = [ordered]@{ "0.0" = $still; "0.55" = @(180, 540, 180); "1.1" = @(360, 1080, 360) }
    scale    = [ordered]@{ "0.0" = $full; "0.45" = @(1.55, 1.55, 1.55); "1.1" = $full }
}
$reform = $animTranscendent.animations["crystal_reform"].bones
$reform["transcendent_core"] = [ordered]@{ scale = [ordered]@{ "0.0" = $full; "0.2" = @(1.3, 1.3, 1.3); "0.45" = $full } }
$parry = $animTranscendent.animations["parry_stance"].bones
$parry["transcendent_halo"] = [ordered]@{
    rotation = [ordered]@{ "0.0" = $still; "0.45" = @(0, 0, 360) }
    scale    = [ordered]@{ "0.0" = $full; "0.1" = @(1.25, 1.25, 1.25); "0.45" = $full }
}

# ------------------------------------------------------------------
# Writers
# ------------------------------------------------------------------
# Blockbench face -> Bedrock face: Bedrock mirrors X
$faceMap = [ordered]@{ north = "north"; east = "west"; south = "south"; west = "east"; up = "up"; down = "down" }

function Convert-Point($p) { return @((Round4 (-$p[0])), (Round4 $p[1]), (Round4 $p[2])) }

function Write-Geo([string]$name, $tierBones) {
    $bones = New-Object System.Collections.ArrayList
    # GeoItemRenderer translates by (0.5, 0.51, 0.5); WhiteScytheRenderer takes the 0.51 back so the root sits at (0, 0, 0)
    [void]$bones.Add([ordered]@{ name = "root"; pivot = @(0, 0, 0) })
    foreach ($b in $tierBones) {
        $cubes = New-Object System.Collections.ArrayList
        foreach ($c in $b.cubes) {
            $uv = [ordered]@{}
            foreach ($f in $faceMap.Keys) { $uv[$faceMap[$f]] = [ordered]@{ uv = @($c.tile[0], $c.tile[1]); uv_size = @(16, 16) } }
            $cube = [ordered]@{
                origin = @((Round4 (-$c.to[0])), (Round4 $c.from[1]), (Round4 $c.from[2]))
                size   = @((Round4 ($c.to[0] - $c.from[0])), (Round4 ($c.to[1] - $c.from[1])), (Round4 ($c.to[2] - $c.from[2])))
                uv     = $uv
            }
            $r = $c.rotation
            if ($r[0] -ne 0 -or $r[1] -ne 0 -or $r[2] -ne 0) {
                $cube["pivot"]    = Convert-Point $c.origin
                $cube["rotation"] = @((Round4 (-$r[0])), (Round4 (-$r[1])), (Round4 $r[2]))
            }
            [void]$cubes.Add($cube)
        }
        $bone = [ordered]@{ name = $b.name; parent = $b.parent; pivot = (Convert-Point $b.pivot) }
        if ($cubes.Count -gt 0) { $bone["cubes"] = $cubes }
        [void]$bones.Add($bone)
    }
    Write-Json (Join-Path $geoDir "$name.geo.json") ([ordered]@{
        format_version = "1.12.0"
        "minecraft:geometry" = @(
            [ordered]@{
                description = [ordered]@{
                    identifier            = "geometry.$name"
                    texture_width         = 64
                    texture_height        = 64
                    visible_bounds_width  = 4
                    visible_bounds_height = 4
                    visible_bounds_offset = @(0, 1.0, 0)
                }
                bones = $bones
            }
        )
    }) 12
}

# Blockbench GeckoLib project, for looking at the model and playing the idle loop
function Write-BlockbenchPreview([string]$name, $tierBones, $anim) {
    $elements = New-Object System.Collections.ArrayList
    $groups = [ordered]@{}
    $top = New-Object System.Collections.ArrayList
    $animators = [ordered]@{}
    foreach ($b in $tierBones) {
        $children = New-Object System.Collections.ArrayList
        foreach ($c in $b.cubes) {
            [void]$children.Add($c.uuid)
            $faces = [ordered]@{}
            foreach ($f in $faceMap.Keys) { $faces[$f] = [ordered]@{ uv = @($c.tile[0], $c.tile[1], ($c.tile[0] + 16), ($c.tile[1] + 16)); texture = 0 } }
            $el = [ordered]@{
                name = $c.name; box_uv = $false; rescale = $false; locked = $false
                from = @($c.from | ForEach-Object { Round4 $_ })
                to = @($c.to | ForEach-Object { Round4 $_ })
                autouv = 0; color = $c.color
                origin = @($c.origin | ForEach-Object { Round4 $_ })
                faces = $faces; type = "cube"; uuid = $c.uuid
            }
            if ($c.hasRotation) { $el["rotation"] = $c.rotation }
            [void]$elements.Add($el)
        }
        $group = [ordered]@{
            name = $b.name; origin = @($b.pivot | ForEach-Object { Round4 $_ }); color = 0; uuid = $b.uuid
            export = $true; mirror_uv = $false; isOpen = $false; locked = $false; visibility = $true; autouv = 0; children = $children
        }
        $groups[$b.name] = $group
        if ($b.parent -eq "root") { [void]$top.Add($group) } else { [void]$groups[$b.parent].children.Add($group) }

        if ($anim.animations.idle.bones.Contains($b.name)) {
            $channels = $anim.animations.idle.bones[$b.name]
            $keys = New-Object System.Collections.ArrayList
            foreach ($ch in @("position", "rotation", "scale")) {
                if ($channels.Contains($ch)) {
                    [void]$keys.Add([ordered]@{
                        channel = $ch
                        data_points = @([ordered]@{ x = "$($channels[$ch][0])"; y = "$($channels[$ch][1])"; z = "$($channels[$ch][2])" })
                        uuid = (New-StableId "$name/$($b.name)/$ch"); time = 0; color = -1; interpolation = "linear"
                    })
                }
            }
            $animators[$b.uuid] = [ordered]@{ name = $b.name; type = "bone"; keyframes = $keys }
        }
    }
    $png = "data:image/png;base64," + [System.Convert]::ToBase64String([System.IO.File]::ReadAllBytes((Join-Path $texDir "$name.png")))
    Write-Json (Join-Path $bbOutDir ($name + "_geckolib.bbmodel")) ([ordered]@{
        meta = [ordered]@{ format_version = "4.10"; model_format = "geckolib_model"; box_uv = $false }
        name = $name
        model_identifier = "geometry.$name"
        visible_box = @(4, 4, 0)
        variable_placeholders = ""
        variable_placeholder_buttons = @()
        timeline_setups = @()
        unhandled_root_fields = @{}
        resolution = [ordered]@{ width = 64; height = 64 }
        elements = $elements
        outliner = @(
            [ordered]@{
                name = "root"; origin = @(0, 0, 0); color = 0; uuid = "00000000-0000-4000-8000-000000000001"
                export = $true; mirror_uv = $false; isOpen = $true; locked = $false; visibility = $true; autouv = 0; children = $top
            }
        )
        textures = @(
            [ordered]@{
                path = "$name.png"; name = "$name.png"; folder = "item"; namespace = "white_scythe"; id = "0"
                width = 64; height = 64; uv_width = 64; uv_height = 64
                particle = $true; use_as_default = $true; layers_enabled = $false; sync_to_project = ""
                render_mode = "default"; render_sides = "auto"; frame_time = 1; frame_order_type = "loop"; frame_order = ""
                frame_interpolate = $false; visible = $true; internal = $true; saved = $true
                uuid = "00000000-0000-4000-8000-000000000002"; source = $png
            }
        )
        display = $bb.display
        animations = @(
            [ordered]@{
                uuid = "00000000-0000-4000-8000-000000000010"; name = "idle"; loop = "loop"; override = $false
                length = $anim.animations.idle.animation_length; snapping = 24; selected = $true
                anim_time_update = ""; blend_weight = ""; start_delay = ""; loop_delay = ""; animators = $animators
            }
        )
    }) 20
}

foreach ($tier in @(
        @{ name = "white_scythe_dormant"; item = "white_scythe_dormant"; bones = $dormant; anim = $animDormant },
        @{ name = "white_scythe_07"; item = "white_scythe_awakened"; bones = $bones07; anim = $animDoc },
        @{ name = "white_scythe_transcendent"; item = "white_scythe"; bones = $transcendent; anim = $animTranscendent })) {
    Write-Geo $tier.name $tier.bones
    Write-Json (Join-Path $animDir "$($tier.name).animation.json") $tier.anim 12
    Write-Json (Join-Path $modelDir "$($tier.item).json") ([ordered]@{ parent = "builtin/entity"; display = $bb.display }) 8
    Write-BlockbenchPreview $tier.name $tier.bones $tier.anim
}
