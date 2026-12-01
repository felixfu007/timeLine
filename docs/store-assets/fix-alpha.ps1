# Re-encodes the rendered store graphics into the PNG color types Play requires:
#   icon-512.png         -> 32-bit ARGB (icon must have an alpha channel)
#   feature-1024x500.png -> 24-bit RGB  (feature graphic must NOT have alpha)
Add-Type -AssemblyName System.Drawing
function Convert-Png($path, $format) {
    $full = (Resolve-Path $path).Path
    $src = [System.Drawing.Bitmap]::FromFile($full)
    $dst = New-Object System.Drawing.Bitmap($src.Width, $src.Height, $format)
    $g = [System.Drawing.Graphics]::FromImage($dst)
    $g.DrawImage($src, 0, 0, $src.Width, $src.Height)
    $g.Dispose(); $src.Dispose()
    $dst.Save($full, [System.Drawing.Imaging.ImageFormat]::Png); $dst.Dispose()
}
Convert-Png "icon-512.png" ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
Convert-Png "feature-1024x500.png" ([System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
