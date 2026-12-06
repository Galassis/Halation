# Halation dependency fetcher
# Downloads required JavaFX modules from Maven Central

$FX_VERSION = "26"
$CC_VERSION = "1.0.3"
$MAVEN = "https://repo1.maven.org/maven2"
$LIB = Join-Path $PSScriptRoot "..\lib"
$FX_MODULES = @("javafx-base", "javafx-graphics", "javafx-controls", "javafx-media")

if (-not (Test-Path $LIB)) { New-Item -ItemType Directory -Path $LIB -Force | Out-Null }

foreach ($module in $FX_MODULES) {
    $jar = "$module-$FX_VERSION-win.jar"
    $jarPath = Join-Path $LIB $jar
    if (-not (Test-Path $jarPath)) {
        $groupId = $module -replace "-", "."
        $url = "$MAVEN/org/openjfx/$module/$FX_VERSION/$jar"
        Write-Host "Downloading $jar..."
        try {
            Invoke-WebRequest -Uri $url -OutFile $jarPath -UseBasicParsing
            Write-Host "  Downloaded $jar"
        } catch {
            Write-Warning "  Failed to download $jar from $url"
            Write-Warning "  $_"
        }
    } else {
        Write-Host "  $jar already exists"
    }
}

# Custom caption
$ccJar = "javafx-customcaption-$CC_VERSION.jar"
$ccJarPath = Join-Path $LIB $ccJar
if (-not (Test-Path $ccJarPath)) {
    $ccUrl = "$MAVEN/net/yetihafen/javafx-customcaption/$CC_VERSION/$ccJar"
    Write-Host "Downloading $ccJar..."
    try {
        Invoke-WebRequest -Uri $ccUrl -OutFile $ccJarPath -UseBasicParsing
        Write-Host "  Downloaded $ccJar"
    } catch {
        Write-Warning "  Failed to download $ccJar from $ccUrl"
        Write-Warning "  $_"
    }
} else {
    Write-Host "  $ccJar already exists"
}

Write-Host "Done."
