@rem ==========================================================================
@rem build.bat — Reader Rabbit 1st Grade Android port
@rem Full automated pipeline:
@rem   1. Run the Python asset-fetch/extraction script (downloads from archive.org,
@rem      unpacks the BIN/CUE, parses ISO-9660, classifies assets, writes
@rem      assets/ + manifest.json).
@rem   2. Build a debug APK.
@rem   3. Build a release APK.
@rem
@rem Prerequisites: Python 3 (with pip), Java JDK 8+, Gradle (bootstrapped by
@rem gradlew.bat). No manual steps.
@rem ==========================================================================
@echo off
setlocal

set ROOT=%~dp0
set SCRIPT="%ROOT%\..\download_and_extract.py"
set GRADLEW="%ROOT%\gradlew.bat"

echo ========================================================================
echo Reader Rabbit 1st Grade — Automated Build Pipeline
echo ========================================================================

:: ---------------------------------------------------------------------------
:: Step 0: Verify prerequisites.
:: ---------------------------------------------------------------------------
echo [0/3] Checking prerequisites...
python --version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Python 3 is required but was not found.
    echo Install Python from https://www.python.org/ and re-run.
    exit /b 1
)

java -version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Java JDK is required but was not found.
    exit /b 1
)

:: ---------------------------------------------------------------------------
:: Step 1: Download & extract assets from the Internet Archive.
:: ---------------------------------------------------------------------------
echo [1/3] Running asset extraction pipeline (download_and_extract.py)...
call python %SCRIPT%
if errorlevel 1 (
    echo ERROR: Asset extraction failed. See extractor.log for details.
    exit /b 1
)
if not exist "%ROOT%\..\assets\manifest.json" (
    echo ERROR: manifest.json was not produced; extraction may have found no assets.
    exit /b 1
)
echo [1/3] Asset extraction complete.

:: ---------------------------------------------------------------------------
:: Step 2: Build debug APK.
:: ---------------------------------------------------------------------------
echo [2/3] Building debug APK...
call %GRADLEW% build
if errorlevel 1 (
    echo ERROR: Debug build failed.
    exit /b 1
)
echo [2/3] Debug APK built.

:: ---------------------------------------------------------------------------
:: Step 3: Build release APK (requires signing properties).
:: ---------------------------------------------------------------------------
echo [3/3] Building release APK...
:: Provide signing via command-line properties, e.g.:
::   build.bat -Porg.gradle.loglevel=quiet -PKstorepass=... -PKpass=... -PKalias=... -PKstore=...
:: If no signing properties are supplied, the release task will fail fast and
:: guide the user.
call %GRADLEW% assembleRelease %*
if errorlevel 1 (
    echo WARN: Release build not signed (no keystore properties passed).
    echo Debug APK is ready at android/app/build/outputs/apk/debug/
    echo To sign the release APK, provide -Kstore, -Kstorepass, -Kpass, -Kalias.
    :: Do not fail the whole pipeline; the debug artifact is the deliverable.
)

echo ========================================================================
echo PIPELINE COMPLETE.
echo Debug APK:  %ROOT%\app\build\outputs\apk\debug\app-debug.apk
echo Assets:     %ROOT%\..\assets (images, audio, data + manifest.json)
echo ========================================================================
exit /b 0
