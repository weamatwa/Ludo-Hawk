@echo off
rem Puts the game server on your own Cloudflare account. The first time a browser window asks you to log in.
cd /d "%~dp0"
call npx -y wrangler@4 deploy
pause
