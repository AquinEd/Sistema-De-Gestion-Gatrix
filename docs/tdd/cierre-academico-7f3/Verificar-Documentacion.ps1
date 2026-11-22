# Comprobación estática: no abre red, datasource ni aplicaciones.
$ErrorActionPreference = 'Stop'
$repo7f3 = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../..'))
$files7f3 = @((Join-Path $repo7f3 'README.md'), (Join-Path $repo7f3 'AGENTS.md')) +
    @(Get-ChildItem -LiteralPath (Join-Path $repo7f3 'docs') -Recurse -File -Filter '*.md' | Select-Object -ExpandProperty FullName)
$failures7f3 = [Collections.Generic.List[string]]::new()
$links7f3 = 0
$anchors7f3 = 0
function Slug7f3([string]$heading7f3) {
    $heading7f3.ToLowerInvariant().Replace(' ', '-').Replace('`', '') -replace '[^\p{L}\p{M}\p{N}_-]', ''
}
foreach ($file7f3 in $files7f3) {
    $source7f3 = [IO.File]::ReadAllText($file7f3) -replace '(?ms)^```.*?^```[^\r\n]*', ''
    foreach ($match7f3 in [regex]::Matches($source7f3, '!?\[[^\]]*\]\(([^)]+)\)')) {
        $url7f3 = $match7f3.Groups[1].Value.Trim('<', '>')
        if ($url7f3 -match '^[a-zA-Z][a-zA-Z0-9+.-]*:') { continue }
        $links7f3++
        $parts7f3 = $url7f3.Split('#', 2)
        $relative7f3 = [Uri]::UnescapeDataString($parts7f3[0])
        $target7f3 = if ($relative7f3) {
            [IO.Path]::GetFullPath((Join-Path (Split-Path $file7f3 -Parent) $relative7f3))
        } else { $file7f3 }
        if (-not (Test-Path -LiteralPath $target7f3)) {
            $failures7f3.Add("$file7f3 -> $url7f3 (destino ausente)")
            continue
        }
        if ((Get-Item -LiteralPath $target7f3).PSIsContainer) {
            if (-not (Get-ChildItem -LiteralPath $target7f3 -Recurse -File | Select-Object -First 1)) {
                $failures7f3.Add("$file7f3 -> $url7f3 (directorio sin archivos)")
            }
        } elseif ($parts7f3.Count -eq 2 -and $parts7f3[1] -and $target7f3.EndsWith('.md')) {
            $anchors7f3++
            $headings7f3 = [regex]::Matches([IO.File]::ReadAllText($target7f3), '(?m)^#{1,6}\s+(.+?)\s*#*\r?$')
            $slugs7f3 = @($headings7f3 | ForEach-Object { Slug7f3 $_.Groups[1].Value })
            if ([Uri]::UnescapeDataString($parts7f3[1]) -notin $slugs7f3) {
                $failures7f3.Add("$file7f3 -> $url7f3 (ancla ausente)")
            }
        }
    }
}
$captures7f3 = @(Get-ChildItem -LiteralPath (Join-Path $repo7f3 'docs') -Recurse -File |
    Where-Object Extension -in @('.png','.jpg','.jpeg','.gif','.webp','.bmp'))
$logs7f3 = @(Get-ChildItem -LiteralPath (Join-Path $repo7f3 'docs') -Recurse -File -Filter '*.log')
if ($captures7f3.Count) { $failures7f3.Add('Quedan capturas en docs') }
if ($logs7f3.Count) { $failures7f3.Add('Quedan logs crudos en docs') }
$failures7f3 | Write-Output
Write-Output "Markdown: $($files7f3.Count); enlaces locales: $links7f3; anclas: $anchors7f3; capturas docs: $($captures7f3.Count); logs docs: $($logs7f3.Count); fallos: $($failures7f3.Count)"
if ($failures7f3.Count) { throw 'Falló la verificación documental' }
