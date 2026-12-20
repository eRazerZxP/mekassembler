@echo off
cd /d "%~dp0"
echo === java === > build.log
java -version >> build.log 2>&1
where java >> build.log 2>&1
echo JAVA_HOME=%JAVA_HOME% >> build.log
echo === build === >> build.log
call gradlew.bat build --no-daemon --console=plain >> build.log 2>&1
echo EXIT=%ERRORLEVEL% >> build.log
