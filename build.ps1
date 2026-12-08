# Immortal Gunner PoC - build script (no Gradle)
# NOTE: keep this file ASCII-only. Windows PowerShell 5.1 reads BOM-less
# .ps1 as ANSI, so Chinese characters in the script get mangled.
$ErrorActionPreference = 'Stop'

$root  = $PSScriptRoot
$jdk   = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin'
$javac = Join-Path $jdk 'javac.exe'
$jar   = Join-Path $jdk 'jar.exe'
$lib   = 'D:\000\.minecraft\libraries'

$immortal = (Get-ChildItem 'D:\000\.minecraft\versions\1.20.1-Forge_47.4.23\mods' -Filter 'immortal-*.jar' |
    Select-Object -First 1).FullName
$tacz = (Get-ChildItem 'D:\DeceasedCraft_CB-5.11.17\.minecraft\versions\DeceasedCraft_CB\mods' -Filter 'tacz-1.20.1-*.jar' |
    Select-Object -First 1).FullName

if (-not $immortal) { throw 'immortal jar not found' }
if (-not $tacz)     { throw 'tacz jar not found' }

$cp = @(
    "$lib\net\minecraft\client\1.20.1-20230612.114412\client-1.20.1-20230612.114412-srg.jar",
    "$lib\net\minecraftforge\forge\1.20.1-47.4.23\forge-1.20.1-47.4.23-client.jar",
    "$lib\net\minecraftforge\forge\1.20.1-47.4.23\forge-1.20.1-47.4.23-universal.jar",
    "$lib\net\minecraftforge\javafmllanguage\1.20.1-47.4.23\javafmllanguage-1.20.1-47.4.23.jar",
    "$lib\net\minecraftforge\fmlcore\1.20.1-47.4.23\fmlcore-1.20.1-47.4.23.jar",
    "$lib\net\minecraftforge\fmlloader\1.20.1-47.4.23\fmlloader-1.20.1-47.4.23.jar",
    "$lib\net\minecraftforge\eventbus\6.2.33\eventbus-6.2.33.jar",
    "$lib\org\spongepowered\mixin\0.8.5\mixin-0.8.5.jar",
    "$lib\com\google\guava\guava\31.1-jre\guava-31.1-jre.jar",
    "$lib\com\mojang\brigadier\1.1.8\brigadier-1.1.8.jar",
    $immortal,
    $tacz
) -join ';'

foreach ($p in $cp.Split(';')) {
    if (-not (Test-Path -LiteralPath $p)) { throw "missing dependency: $p" }
}

$build   = Join-Path $root 'build'
$classes = Join-Path $build 'classes'
Remove-Item -LiteralPath $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes | Out-Null

$sources = Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -Filter *.java |
    ForEach-Object { $_.FullName }
if ($sources.Count -eq 0) { throw 'no sources' }

Write-Host "compiling $($sources.Count) files..."
& $javac -encoding UTF-8 -proc:none -nowarn -source 17 -target 17 -cp $cp -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed ($LASTEXITCODE)" }

Copy-Item -Path (Join-Path $root 'src\main\resources\*') -Destination $classes -Recurse -Force

$manifest = Join-Path $build 'MANIFEST.MF'
@"
Manifest-Version: 1.0
MixinConfigs: mixins.immortalgunner.json
Implementation-Title: Immortal Gunner PoC
Implementation-Version: 0.1.0
"@ | Set-Content -LiteralPath $manifest -Encoding ASCII

$dist = Join-Path $root 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$jarPath = Join-Path $dist 'immortal_gunner-0.1.0.jar'
if (Test-Path -LiteralPath $jarPath) { Remove-Item -LiteralPath $jarPath -Force }

& $jar --create --file $jarPath --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed ($LASTEXITCODE)" }

Write-Host "output: $jarPath"
Get-Item -LiteralPath $jarPath | Select-Object Name, Length
