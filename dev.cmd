@echo off
rem Starts dev.sh with the sh of Git for Windows. Docker is the one of Docker Desktop.
setlocal
for /f "delims=" %%p in ('git --exec-path 2^>nul') do set "TAWA_SH=%%p/../../../bin/sh.exe"
if not defined TAWA_SH goto nogit
set "TAWA_SH=%TAWA_SH:/=\%"
if not exist "%TAWA_SH%" goto nogit
rem The end of the script gives back the folder it was started in.
cd /d "%~dp0"
if not defined TAWA_SIGNING set "TAWA_SIGNING=%USERPROFILE%\.tawa-signing"
set "TAWA_GITCONFIG=%USERPROFILE%\.gitconfig"
for /f "delims=" %%v in ('git config core.autocrlf 2^>nul') do set "TAWA_AUTOCRLF=%%v"
if /i "%~1"=="publish" goto publish
"%TAWA_SH%" dev.sh %*
exit /b %errorlevel%

:publish
rem The sign-in of gh is on the Windows side. It goes through the pipe, so it is in no file or command line.
set "TAWA_TOKEN_ON_STDIN=1"
rem The web app goes to Cloudflare from here too, with the sign-in of wrangler on Windows.
echo %* | findstr /c:"--dry-run" >nul && goto release
where npx >nul 2>&1 || goto nonode
pushd "%~dp0web"
call npx --yes wrangler@4 whoami 2>&1 | findstr /c:"not authenticated" >nul && goto signedout
popd
:release
gh auth token | "%TAWA_SH%" dev.sh %*
if errorlevel 1 exit /b 1
echo %* | findstr /c:"--dry-run" >nul && exit /b 0
pushd "%~dp0web"
call npx --yes wrangler@4 deploy
if errorlevel 1 goto webfailed
popd
exit /b 0

:nogit
echo Git for Windows is needed.
exit /b 1

:nonode
echo Node.js is needed for the web app, nothing published.
exit /b 1

:signedout
popd
echo Not signed in to Cloudflare, nothing published. Run "npx wrangler@4 login" first.
exit /b 1

:webfailed
popd
echo The release is out, but the web app was not published. In the web folder: npx wrangler@4 deploy
exit /b 1
