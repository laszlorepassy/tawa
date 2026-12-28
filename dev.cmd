@echo off
rem Starts dev.sh in WSL, where Docker is. TAWA_WSL can name a distribution other than Debian.
setlocal
if not defined TAWA_WSL set "TAWA_WSL=Debian"
if not defined TAWA_SIGNING set "TAWA_SIGNING=%USERPROFILE%\.tawa-signing"
set "TAWA_GITCONFIG=%USERPROFILE%\.gitconfig"
for /f "delims=" %%v in ('git config core.autocrlf 2^>nul') do set "TAWA_AUTOCRLF=%%v"
set "WSLENV=%WSLENV%:TAWA_SIGNING/p:TAWA_GITCONFIG/p:TAWA_AUTOCRLF:TAWA_TOKEN_ON_STDIN"
set "DEV=wsl -d %TAWA_WSL% -u root --cd "%~dp0." -e sh dev.sh"
if /i "%~1"=="publish" goto publish
%DEV% %*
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
gh auth token | %DEV% %*
if errorlevel 1 exit /b 1
echo %* | findstr /c:"--dry-run" >nul && exit /b 0
pushd "%~dp0web"
call npx --yes wrangler@4 deploy
if errorlevel 1 goto webfailed
popd
exit /b 0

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
