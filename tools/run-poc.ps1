param([switch]$ProgressionSelfTest, [string]$QuickPlayWorld = '', [switch]$MixinDebug)
# 用一个独立 gameDir 启动 PoC 测试实例（mods 用硬链接，不碰玩家自己的存档/配置）
$ErrorActionPreference = 'Stop'

$mc     = 'D:\000\.minecraft'
$verDir = Join-Path $mc 'versions\1.20.1-Forge_47.4.23'
$verName = '1.20.1-Forge_47.4.23'
$gameDir = 'D:\dsh-main\immortal-tacz\test-instance'
$modsSrc = Join-Path $verDir 'mods'
$modsDst = Join-Path $gameDir 'mods'

New-Item -ItemType Directory -Force -Path $modsDst | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $gameDir 'logs') | Out-Null

# 硬链接原 mods（同盘，秒建，不占空间）
foreach ($f in Get-ChildItem -LiteralPath $modsSrc -Filter *.jar) {
    $dst = Join-Path $modsDst $f.Name
    if (-not (Test-Path -LiteralPath $dst)) {
        New-Item -ItemType HardLink -Path $dst -Target $f.FullName | Out-Null
    }
}
# PoC 本体
Copy-Item -LiteralPath 'D:\dsh-main\immortal-tacz\dist\immortal_gunner-0.1.0.jar' -Destination $modsDst -Force

# 关掉全屏，避免测试时霸屏
$options = Join-Path $gameDir 'options.txt'
"fullscreen:false`nlang:zh_cn`nguiScale:2" | Set-Content -LiteralPath $options -Encoding ASCII

$json = Get-Content -LiteralPath (Join-Path $verDir "$verName.json") -Raw | ConvertFrom-Json
$libRoot = Join-Path $mc 'libraries'

function Test-Rules($rules) {
    if (-not $rules) { return $true }
    $allow = $false
    foreach ($r in $rules) {
        $match = $true
        if ($r.os) {
            if ($r.os.name -and $r.os.name -ne 'windows') { $match = $false }
            if ($r.os.arch) { $match = $false }   # 只关心 x64
        }
        if ($r.features) { $match = $false }
        if ($match) { $allow = ($r.action -eq 'allow') }
    }
    return $allow
}

$paths = New-Object System.Collections.Generic.List[string]
foreach ($lib in $json.libraries) {
    if (-not (Test-Rules $lib.rules)) { continue }
    if ($lib.downloads -and $lib.downloads.artifact -and $lib.downloads.artifact.path) {
        $paths.Add((Join-Path $libRoot ($lib.downloads.artifact.path -replace '/', '\')))
    }
}
$clientJar = Join-Path $verDir "$verName.jar"
$paths.Add($clientJar)
$cp = ($paths -join ';')

$natives = Join-Path $verDir "$verName-natives"

$jvmStrings = @()
foreach ($a in $json.arguments.jvm) {
    if ($a -is [string]) { $jvmStrings += $a }
}

$subs = @{
    '${natives_directory}'    = $natives
    '${launcher_name}'        = 'PCL'
    '${launcher_version}'     = '2.12'
    '${classpath}'            = $cp
    '${version_name}'         = $verName
    '${library_directory}'    = $libRoot
    '${classpath_separator}'  = ';'
}
$jvm = foreach ($a in $jvmStrings) {
    $s = $a
    foreach ($k in $subs.Keys) { $s = $s.Replace($k, $subs[$k]) }
    $s
}

$gameArgs = @(
    '--username', 'Haodidi_awa',
    '--version', $verName,
    '--gameDir', $gameDir,
    '--assetsDir', (Join-Path $mc 'assets'),
    '--assetIndex', '5',
    '--uuid', '3ce606843c114d1781903edcf9bc536c',
    '--accessToken', '0',
    '--clientId', '0',
    '--xuid', '0',
    '--userType', 'msa',
    '--versionType', 'PCL',
    '--width', '854',
    '--height', '480',
    '--launchTarget', 'forgeclient',
    '--fml.forgeVersion', '47.4.23',
    '--fml.mcVersion', '1.20.1',
    '--fml.forgeGroup', 'net.minecraftforge',
    '--fml.mcpVersion', '20230612.114412'
)

$java = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot\bin\java.exe'
$extraJvm = @()
if ($ProgressionSelfTest) { $extraJvm += '-Dimmortalgunner.progressionSelfTest=true' }
if ($MixinDebug) { $extraJvm += '-Dmixin.debug.export=true' }
if ($QuickPlayWorld) { $gameArgs += @('--quickPlaySingleplayer', $QuickPlayWorld) }
$all = @('-Xmx4G', '-Xms1G') + $extraJvm + $jvm + @($json.mainClass) + $gameArgs

Write-Host "启动: $java"
Write-Host "gameDir: $gameDir"
Write-Host "参数数量: $($all.Count)"

& $java @all
exit $LASTEXITCODE
