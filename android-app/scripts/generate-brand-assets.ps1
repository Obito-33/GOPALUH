param([string]$ResourceRoot = (Join-Path $PSScriptRoot '../android/src-tauri/gen/android/app/src/main/res'))
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function Draw-GopaluhMark([System.Drawing.Graphics]$Graphics, [float]$Scale) {
    $state = $Graphics.Save()
    $Graphics.ScaleTransform($Scale, $Scale)
    $blue = [System.Drawing.ColorTranslator]::FromHtml('#168BFF')
    $ice = [System.Drawing.ColorTranslator]::FromHtml('#57C5FF')
    $pen = [System.Drawing.Pen]::new($blue, 5)
    $pen.StartCap = $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $Graphics.DrawArc($pen, 20, 20, 68, 68, 26, 289)
    $pen.Color = $ice
    $pen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
    $points = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new(73,45), [System.Drawing.PointF]::new(55,45),
        [System.Drawing.PointF]::new(42,58), [System.Drawing.PointF]::new(54,70),
        [System.Drawing.PointF]::new(71,70), [System.Drawing.PointF]::new(82,59),
        [System.Drawing.PointF]::new(61,59))
    $Graphics.DrawLines($pen, $points)
    $pen.Width = 2.5
    $Graphics.DrawLine($pen, 35,32,43,27)
    $Graphics.DrawLine($pen, 77,80,84,73)
    $brush = [System.Drawing.SolidBrush]::new($ice)
    $Graphics.FillEllipse($brush, 78,31,6,6)
    $brush.Dispose()
    $pen.Dispose()
    $Graphics.Restore($state)
}

foreach ($density in @(@('mdpi',48), @('hdpi',72), @('xhdpi',96), @('xxhdpi',144), @('xxxhdpi',192))) {
    $folder = Join-Path $ResourceRoot ("mipmap-" + $density[0])
    foreach ($kind in @('ic_launcher', 'ic_launcher_round', 'ic_launcher_foreground')) {
        $size = [int]$density[1]
        if ($kind -eq 'ic_launcher_foreground') { $size = [int]($size * 2.25) }
        $bitmap = [System.Drawing.Bitmap]::new($size, $size)
        $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
        $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
        $graphics.Clear([System.Drawing.Color]::Transparent)
        if ($kind -ne 'ic_launcher_foreground') {
            $background = [System.Drawing.SolidBrush]::new([System.Drawing.ColorTranslator]::FromHtml('#07111F'))
            if ($kind -eq 'ic_launcher_round') {
                $graphics.FillEllipse($background, 0, 0, $size, $size)
            } else {
                $graphics.FillRectangle($background, 0, 0, $size, $size)
            }
            $background.Dispose()
        }
        Draw-GopaluhMark $graphics ($size / 108.0)
        $graphics.Dispose()
        $bitmap.Save((Join-Path $folder ($kind + '.png')), [System.Drawing.Imaging.ImageFormat]::Png)
        $bitmap.Dispose()
    }
}

$banner = [System.Drawing.Bitmap]::new(320,180)
$g = [System.Drawing.Graphics]::FromImage($banner)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.Clear([System.Drawing.ColorTranslator]::FromHtml('#07111F'))
$g.TranslateTransform(10,36)
Draw-GopaluhMark $g 1
$g.ResetTransform()
$font = [System.Drawing.Font]::new('Segoe UI', 27, [System.Drawing.FontStyle]::Bold)
$ink = [System.Drawing.SolidBrush]::new([System.Drawing.ColorTranslator]::FromHtml('#57C5FF'))
$g.DrawString('GOPALUH', $font, $ink, 120, 65)
$ink.Dispose()
$font.Dispose()
$g.Dispose()
$banner.Save((Join-Path $ResourceRoot 'drawable-xhdpi/gopaluh_banner.png'), [System.Drawing.Imaging.ImageFormat]::Png)
$banner.Dispose()

$public = Join-Path $PSScriptRoot '../frontend/public'
foreach ($asset in @(@('apple-touch-icon.png',180), @('pwa-192x192.png',192), @('pwa-512x512.png',512), @('favicon.png',256))) {
    $size = [int]$asset[1]
    $bitmap = [System.Drawing.Bitmap]::new($size, $size)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.Clear([System.Drawing.ColorTranslator]::FromHtml('#07111F'))
    Draw-GopaluhMark $graphics ($size / 108.0)
    $graphics.Dispose()
    $bitmap.Save((Join-Path $public $asset[0]), [System.Drawing.Imaging.ImageFormat]::Png)
    $bitmap.Dispose()
}
$png = [System.IO.File]::ReadAllBytes((Join-Path $public 'favicon.png'))
$stream = [System.IO.File]::Create((Join-Path $public 'favicon.ico'))
$writer = [System.IO.BinaryWriter]::new($stream)
try {
    $writer.Write([uint16]0)
    $writer.Write([uint16]1)
    $writer.Write([uint16]1)
    $writer.Write([byte]0)
    $writer.Write([byte]0)
    $writer.Write([byte]0)
    $writer.Write([byte]0)
    $writer.Write([uint16]1)
    $writer.Write([uint16]32)
    $writer.Write([uint32]$png.Length)
    $writer.Write([uint32]22)
    $writer.Write([byte[]]$png)
} finally {
    $writer.Dispose()
    $stream.Dispose()
}
