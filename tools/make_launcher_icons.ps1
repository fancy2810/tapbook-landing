Add-Type -AssemblyName System.Drawing

function New-NotebookIcon {
    param([int]$Size, [string]$Path, [bool]$Round)
    $bmp = New-Object System.Drawing.Bitmap $Size, $Size
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.Clear([System.Drawing.Color]::White)

    if ($Round) {
        $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
        $clip.AddEllipse(0, 0, $Size - 1, $Size - 1)
        $g.SetClip($clip)
        $g.Clear([System.Drawing.Color]::White)
    }

    $s = $Size
    $left = [int]($s * 0.22)
    $top = [int]($s * 0.20)
    $w = [int]($s * 0.48)
    $h = [int]($s * 0.56)
    $spine = [int]($s * 0.08)
    $edge = [int]($s * 0.08)

    $shadow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(28, 0, 0, 0))
    $g.FillRectangle($shadow, ($left + [int]($s * 0.04)), ($top + [int]($s * 0.05)), ($w + $edge), $h)

    $pageDark = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 232, 246, 238))
    $pageLight = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)
    $edgePts = @(
        (New-Object System.Drawing.Point ($left + $w), $top),
        (New-Object System.Drawing.Point ($left + $w + $edge), ($top + [int]($s * 0.06))),
        (New-Object System.Drawing.Point ($left + $w + $edge), ($top + $h + [int]($s * 0.04))),
        (New-Object System.Drawing.Point ($left + $w), ($top + $h))
    )
    $g.FillPolygon($pageDark, $edgePts)

    $cover = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 11, 110, 79))
    $lip = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 8, 63, 46))
    $g.FillRectangle($cover, $left, $top, $w, $h)
    $g.FillRectangle($lip, $left, ($top + $h - [int]($s * 0.05)), $w, [int]($s * 0.05))
    $g.FillRectangle($lip, $left, $top, $spine, $h)

    $gold = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 232, 197, 71))
    $g.FillRectangle($gold, $left, ($top + [int]($h * 0.28)), $spine, [int]($s * 0.05))

    $lines = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 212, 240, 228))
    $lineX = $left + $spine + [int]($s * 0.06)
    $lineW = [int]($w * 0.62)
    $lineH = [int]([Math]::Max(2, $s * 0.035))
    0..3 | ForEach-Object {
        $ly = $top + [int]($h * 0.22) + $_ * [int]($h * 0.16)
        $lw = $lineW - ($_ * [int]($s * 0.03))
        $g.FillRectangle($lines, $lineX, $ly, $lw, $lineH)
    }

    $bmX = $left + [int]($w * 0.62)
    $bmW = [int]($s * 0.08)
    $bmPts = @(
        (New-Object System.Drawing.Point $bmX, $top),
        (New-Object System.Drawing.Point ($bmX + $bmW), $top),
        (New-Object System.Drawing.Point ($bmX + $bmW), ($top + [int]($h * 0.32))),
        (New-Object System.Drawing.Point ($bmX + [int]($bmW / 2)), ($top + [int]($h * 0.24))),
        (New-Object System.Drawing.Point $bmX, ($top + [int]($h * 0.32)))
    )
    $g.FillPolygon($gold, $bmPts)

    $dir = Split-Path $Path
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
    $bmp.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose()
    $bmp.Dispose()
}

$root = Join-Path $PSScriptRoot "..\app\src\main\res"
$densities = @{
    "mipmap-mdpi" = 48
    "mipmap-hdpi" = 72
    "mipmap-xhdpi" = 96
    "mipmap-xxhdpi" = 144
    "mipmap-xxxhdpi" = 192
}
foreach ($d in $densities.GetEnumerator()) {
    New-NotebookIcon -Size $d.Value -Path (Join-Path $root "$($d.Key)\ic_launcher.png") -Round $false
    New-NotebookIcon -Size $d.Value -Path (Join-Path $root "$($d.Key)\ic_launcher_round.png") -Round $true
}
Write-Output "ok"
