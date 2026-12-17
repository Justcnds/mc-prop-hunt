$ErrorActionPreference = "Stop"

$ProjectDir = $PSScriptRoot
$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
$Javac = Join-Path $JdkBin "javac.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$McRoot = "D:\mc\PCL全版本\.minecraft"
$McInstance = Join-Path $McRoot "versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器"
$McIntermediary = Join-Path $McInstance ".fabric\remappedJars\minecraft-1.20.4-0.17.2\client-intermediary.jar"
$ProcessedMods = Join-Path $McInstance ".fabric\processedMods"
$ModsDir = Join-Path $McInstance "mods"
$LibRoot = Join-Path $McRoot "libraries"

$FabricApiJars = Get-ChildItem -Path $ProcessedMods -Filter "fabric-*.jar" | Select-Object -ExpandProperty FullName
$ModMenuJar = Get-ChildItem -LiteralPath $ModsDir -File | Where-Object { $_.Name -like "*modmenu*.jar" } | Select-Object -First 1 -ExpandProperty FullName
$CnHubJar = "E:\cursorProject\mc-cn-hub\build\libs\mc-cn-hub-shell.jar"
$MixinJar = Join-Path $LibRoot "net\fabricmc\sponge-mixin\0.16.3+mixin.0.8.7\sponge-mixin-0.16.3+mixin.0.8.7.jar"
$JomlJar = Join-Path $LibRoot "org\joml\joml\1.10.5\joml-1.10.5.jar"

$CompileJars = @(
    $CnHubJar,
    $ModMenuJar,
    $McIntermediary,
    (Join-Path $LibRoot "net\fabricmc\fabric-loader\0.17.2\fabric-loader-0.17.2.jar"),
    $MixinJar,
    $JomlJar,
    (Join-Path $LibRoot "com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"),
    (Join-Path $LibRoot "org\slf4j\slf4j-api\2.0.7\slf4j-api-2.0.7.jar"),
    (Join-Path $LibRoot "com\google\guava\guava\32.1.2-jre\guava-32.1.2-jre.jar"),
    (Join-Path $LibRoot "com\mojang\brigadier\1.2.9\brigadier-1.2.9.jar"),
    (Join-Path $LibRoot "com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar"),
    (Join-Path $LibRoot "it\unimi\dsi\fastutil\8.5.12\fastutil-8.5.12.jar"),
    (Join-Path $LibRoot "org\lwjgl\lwjgl-glfw\3.3.2\lwjgl-glfw-3.3.2.jar"),
    (Join-Path $LibRoot "io\netty\netty-buffer\4.1.97.Final\netty-buffer-4.1.97.Final.jar")
) + $FabricApiJars

foreach ($j in $CompileJars) {
    if (-not (Test-Path -LiteralPath $j)) {
        throw "Missing compile dependency JAR: $j"
    }
}

$BuildDir = Join-Path $ProjectDir "build"
$ShellClasses = Join-Path $BuildDir "classes\shell"
$ToolsClasses = Join-Path $BuildDir "classes\tools"
$LibsOut = Join-Path $BuildDir "libs"

if (Test-Path -LiteralPath $ShellClasses) { Remove-Item -LiteralPath $ShellClasses -Recurse -Force }
if (Test-Path -LiteralPath $ToolsClasses) { Remove-Item -LiteralPath $ToolsClasses -Recurse -Force }
New-Item -ItemType Directory -Path $ShellClasses -Force | Out-Null
New-Item -ItemType Directory -Path $ToolsClasses -Force | Out-Null
New-Item -ItemType Directory -Path $LibsOut -Force | Out-Null

$Classpath = $CompileJars -join ";"
$ShellSources = Get-ChildItem -Path (Join-Path $ProjectDir "src\shell\java") -Recurse -Filter "*.java" |
    Select-Object -ExpandProperty FullName

Write-Host "[build-shell] Compiling static shell ($($ShellSources.Count) files)..."
& $Javac --release 17 -encoding UTF-8 -proc:none -Xlint:unchecked -cp $Classpath -d $ShellClasses $ShellSources
if ($LASTEXITCODE -ne 0) {
    throw "Shell compilation failed with exit code $LASTEXITCODE"
}

Write-Host "[build-shell] Copying resources..."
$ResDir = Join-Path $ProjectDir "src\shell\resources"
Copy-Item -Path (Join-Path $ResDir "*") -Destination $ShellClasses -Recurse -Force

$OutJar = Join-Path $LibsOut "mc-prop-hunt-shell-1.0.0.jar"
$Manifest = Join-Path $ResDir "META-INF\MANIFEST.MF"
try {
    & $JarTool cfm $OutJar $Manifest -C $ShellClasses .
    if ($LASTEXITCODE -ne 0) { throw "jar failed" }
} catch {
    $OutJar = Join-Path $LibsOut "mc-prop-hunt-shell-next.jar"
    Write-Warning "[build-shell] mc-prop-hunt-shell-1.0.0.jar is locked by attached JVM; packaging $OutJar instead."
    & $JarTool cfm $OutJar $Manifest -C $ShellClasses .
    if ($LASTEXITCODE -ne 0) { throw "Shell JAR packaging failed" }
}

$InstalledJar = Join-Path $ModsDir "mc-prop-hunt-shell-1.0.0.jar"
try {
    Copy-Item -LiteralPath $OutJar -Destination $InstalledJar -Force
    Write-Host "[build-shell] Installed shell mod to: $InstalledJar"
} catch {
    Write-Warning "[build-shell] Could not overwrite $InstalledJar (Minecraft is running and locks mods/*.jar). Shell classes updated in build/ for next restart."
}

$ToolSources = Get-ChildItem -Path (Join-Path $ProjectDir "src\tools\java") -Recurse -Filter "*.java" |
    Select-Object -ExpandProperty FullName
Write-Host "[build-shell] Compiling HotAttach..."
& $Javac --release 17 -encoding UTF-8 -d $ToolsClasses $ToolSources
if ($LASTEXITCODE -ne 0) {
    throw "HotAttach compilation failed"
}
Write-Host "[build-shell] Done."
