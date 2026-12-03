@echo off
echo ============================================
echo   Library Management System (Java + SQLite)
echo ============================================

if not exist bin mkdir bin

echo Compiling Java source files...
javac -d bin -cp "lib/*" src/com/library/model/*.java src/com/library/db/*.java src/com/library/service/*.java src/com/library/*.java

if %errorlevel% neq 0 (
    echo.
    echo [ERROR] Compilation failed. Make sure JDK 17+ is installed and on PATH.
    pause
    exit /b 1
)

echo Starting Library Management System server...
echo Open http://localhost:8080 in your browser.
java -cp "bin;lib/*" com.library.Main
pause
