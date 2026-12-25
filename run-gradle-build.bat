@rem Direct Gradle build — bypasses wrapper parsing issues.
@set "GRADLE_BIN=%USERPROFILE%\.gradle\dists\8.4\bin\gradle"
@echo Using Gradle: %GRADLE_BIN%
@call %GRADLE_BIN% --no-daemon --project-dir "C:\Users\alexs\readerrabbit-port\android" build
