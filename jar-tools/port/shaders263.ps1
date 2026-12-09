# Makes 26.3 copies of the client's shaders (compat/resources/assets/spectre/shaders, which replace the jar's).
# 26.3 compiles GLSL to SPIR-V, which needs explicit locations on shader inputs/outputs (like its own shaders):
# adds "#extension GL_ARB_separate_shader_objects : require" and "layout(location = N)" to in/out variables.
# The shader code itself is unchanged. Usage: shaders263.ps1 -Jar build\doglover-client-0.9.24+mc26.2.jar
param([Parameter(Mandatory = $true)][string]$Jar)
$out = Join-Path $PSScriptRoot 'compat\resources\assets\spectre\shaders'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$z = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $Jar).Path)
try {
    foreach ($e in $z.Entries) {
        if ($e.FullName -notmatch '^assets/spectre/shaders/(.+\.(fsh|vsh|glsl))$') { continue }
        $rel = $Matches[1]
        $r = New-Object IO.StreamReader($e.Open()); $src = $r.ReadToEnd(); $r.Close()
        $src = $src.Replace("`r`n", "`n")
        if ($src -notmatch 'GL_ARB_separate_shader_objects') {
            $src = [regex]::Replace($src, '(?m)^(#version[^\n]*\n)', "`$1#extension GL_ARB_separate_shader_objects : require`n", 1)
        }
        foreach ($dir in 'in', 'out') {
            $n = 0
            $src = [regex]::Replace($src, "(?m)^$dir\s+(\w+)\s+(\w+)\s*;", { param($m) $s = "layout(location = $n) $dir $($m.Groups[1].Value) $($m.Groups[2].Value);"; $script:n++; $s })
        }
        $dest = Join-Path $out $rel
        New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
        [IO.File]::WriteAllText($dest, $src)
        Write-Host "wrote $rel"
    }
} finally { $z.Dispose() }
