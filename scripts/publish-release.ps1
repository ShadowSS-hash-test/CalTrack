param(
  [Parameter(Mandatory = $true)]
  [string]$Version,
  [string]$Notes = "CalTrack v$Version"
)

$ErrorActionPreference = "Stop"
$cleanVersion = $Version.TrimStart("v", "V")
$tag = "v$cleanVersion"

if (-not $env:JAVA_HOME) {
  $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
  if ($jdk) { $env:JAVA_HOME = $jdk }
}

Write-Host "Building release APK for $tag..."
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Gradle build failed." }

New-Item -ItemType Directory -Force dist | Out-Null
$apkPath = "dist\CalTrack-$tag.apk"
Copy-Item "app\build\outputs\apk\release\app-release.apk" $apkPath -Force

$gh = if (Get-Command gh -ErrorAction SilentlyContinue) { "gh" } else { "C:\Program Files\GitHub CLI\gh.exe" }
Write-Host "Publishing GitHub Release $tag with $apkPath..."
& $gh release create $tag $apkPath --title "CalTrack $tag" --notes $Notes
Write-Host "Done! Phones running older versions will now see update $tag."
