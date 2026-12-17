$ErrorActionPreference = "Stop"

$ProjectDir = $PSScriptRoot
$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
$Javac = Join-Path $JdkBin "javac.exe"
$Java = Join-Path $JdkBin "java.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$McRoot = "D:\mc\PCL全版本\.minecraft"
$McInstance = Join-Path $McRoot "versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器"
$McIntermediary = Join-Path $McInstance ".fabric\remappedJars\minecraft-1.20.4-0.17.2\client-intermediary.jar"
$ProcessedMods = Join-Path $McInstance ".fabric\processedMods"
$LibRoot = Join-Path $McRoot "libraries"

$FabricApiJars = Get-ChildItem -Path $ProcessedMods -Filter "fabric-*.jar" | Select-Object -ExpandProperty FullName
$JomlJar = Join-Path $LibRoot "org\joml\joml\1.10.5\joml-1.10.5.jar"
$ShellClasses = Join-Path $ProjectDir "build\classes\shell"
$ToolsClasses = Join-Path $ProjectDir "build\classes\tools"
$CnHubJar = "E:\cursorProject\mc-cn-hub\build\libs\mc-cn-hub-shell.jar"

if (-not (Test-Path -LiteralPath $ShellClasses)) {
    throw "Shell classes not built yet. Run build-shell.ps1 first."
}

$CompileJars = @(
    $CnHubJar,
    $ShellClasses,
    $McIntermediary,
    (Join-Path $LibRoot "net\fabricmc\fabric-loader\0.17.2\fabric-loader-0.17.2.jar"),
    $JomlJar,
    (Join-Path $LibRoot "com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"),
    (Join-Path $LibRoot "org\slf4j\slf4j-api\2.0.7\slf4j-api-2.0.7.jar"),
    (Join-Path $LibRoot "com\google\guava\guava\32.1.2-jre\guava-32.1.2-jre.jar"),
    (Join-Path $LibRoot "com\mojang\brigadier\1.2.9\brigadier-1.2.9.jar"),
    (Join-Path $LibRoot "com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar"),
    (Join-Path $LibRoot "it\unimi\dsi\fastutil\8.5.12\fastutil-8.5.12.jar"),
    (Join-Path $LibRoot "org\lwjgl\lwjgl\3.3.2\lwjgl-3.3.2.jar"),
    (Join-Path $LibRoot "org\lwjgl\lwjgl-glfw\3.3.2\lwjgl-glfw-3.3.2.jar"),
    (Join-Path $LibRoot "io\netty\netty-buffer\4.1.97.Final\netty-buffer-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-common\4.1.97.Final\netty-common-4.1.97.Final.jar")
) + $FabricApiJars

$HotClasses = Join-Path $ProjectDir "build\classes\hot"
$LibsOut = Join-Path $ProjectDir "build\libs"
if (Test-Path -LiteralPath $HotClasses) { Remove-Item -LiteralPath $HotClasses -Recurse -Force }
New-Item -ItemType Directory -Path $HotClasses -Force | Out-Null
New-Item -ItemType Directory -Path $LibsOut -Force | Out-Null

$Classpath = $CompileJars -join ";"
$HotSources = Get-ChildItem -Path (Join-Path $ProjectDir "src\hot\java") -Recurse -Filter "*.java" |
    Select-Object -ExpandProperty FullName

Write-Host "[build-hot] Compiling hot engine ($($HotSources.Count) files)..."
& $Javac --release 17 -encoding UTF-8 -proc:none -Xlint:unchecked -cp $Classpath -d $HotClasses $HotSources
if ($LASTEXITCODE -ne 0) {
    throw "Hot engine compilation failed"
}

$HotJar = Join-Path $LibsOut "mc-prop-hunt-hot.jar"
$Manifest = Join-Path $ProjectDir "src\shell\resources\META-INF\MANIFEST.MF"
& $JarTool cfm $HotJar $Manifest -C $HotClasses .
if ($LASTEXITCODE -ne 0) {
    throw "Hot JAR packaging failed"
}

$CfgHotDir = Join-Path $McInstance "config\mc-prop-hunt"
New-Item -ItemType Directory -Path $CfgHotDir -Force | Out-Null
$CfgHotJar = Join-Path $CfgHotDir "hot.jar"
Copy-Item -LiteralPath $HotJar -Destination $CfgHotJar -Force
Write-Host "[build-hot] Built and staged hot JAR: $HotJar"

# Attempt live hot-attach if Minecraft is currently running
if (Test-Path -LiteralPath $ToolsClasses) {
    $ShellOutJar = Join-Path $LibsOut "mc-prop-hunt-shell-1.0.0.jar"
    if (Test-Path -LiteralPath $ShellOutJar) {
        Write-Host "[build-hot] Checking for running Minecraft JVM to hot-attach..."
        try {
            & $Java -cp $ToolsClasses com.prophunt.tools.HotAttach auto $ShellOutJar $HotJar
        } catch {
            Write-Host "[build-hot] Live attach skipped (Minecraft not running)."
        }
    }
}
