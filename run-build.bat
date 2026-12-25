@rem Wrapper to set JAVA_HOME and run Gradle build.
@setlocal
set JAVA_HOME=C:\Program Files\Java\jdk-21.0.12.1
echo JAVA_HOME=%JAVA_HOME%
call "C:\Users\alexs\readerrabbit-port\android\gradlew.bat" %*