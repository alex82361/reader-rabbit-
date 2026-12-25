# Run Gradle build via Start-Process to avoid PowerShell argument parsing issues.
$gradleScript = "C:\Users\alexs\readerrabbit-port\android\gradlew.bat"
$logFile = "C:\Users\alexs\readerrabbit-port\gradle-build.log"

Write-Host "Starting Gradle build..."
$process = Start-Process -FilePath $gradleScript -ArgumentList @("build") -Wait -RedirectStandardOutput $logFile -RedirectStandardError $logFile

if ($process.ExitCode -eq 0) {
    Write-Host "Build succeeded (exit code 0)."
} else {
    Write-Host "Build failed (exit code $($process.ExitCode))."
}
Get-Content $logFile | Write-Host
exit $process.ExitCode
