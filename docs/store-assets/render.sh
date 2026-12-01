#!/bin/sh
# Renders the store graphics from their HTML sources with headless Chrome (run from this folder).
# Afterwards feature-1024x500.png must be re-encoded without alpha (Play requires 24-bit PNG):
# see fix-alpha.ps1.
CHROME="/c/Program Files/Google/Chrome/Application/chrome.exe"
D=$(cygpath -m "$(pwd)")
"$CHROME" --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files --default-background-color=00000000 --window-size=512,512 --screenshot="$D/icon-512.png" "file:///$D/icon-512.html"
"$CHROME" --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files --window-size=1024,500 --screenshot="$D/feature-1024x500.png" "file:///$D/feature-1024x500.html"
