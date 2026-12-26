@echo off
cd /d "%~dp0"
title SWIPIZY - serveur de test (laisser ouvert)
echo.
echo  SWIPIZY - serveur de test
echo  -------------------------
echo.
echo  Adresse a taper dans l'appli SWIPIZY (onglet Pro, bouton Serveur en haut) :
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do echo        %%a:8095
echo.
echo  Le telephone doit etre sur le meme Wi-Fi que cet ordinateur.
echo  Si Windows demande l'autorisation du pare-feu : cochez "Reseaux prives",
echo  puis cliquez sur "Autoriser l'acces".
echo.
echo  Page d'administration : http://127.0.0.1:8095/_/
echo  (le serveur BEAUTIZY, lui, utilise le port 8090 : les deux peuvent tourner ensemble)
echo.
echo  LAISSEZ CETTE FENETRE OUVERTE. La fermer arrete le serveur.
echo.
start "" "http://127.0.0.1:8095/_/"
pocketbase.exe serve --http=0.0.0.0:8095 --dir=donnees --migrationsDir=pb_migrations --hooksDir=pb_hooks
echo.
echo  Le serveur s'est arrete. Si un message d'erreur apparait au-dessus, envoyez-en une photo.
pause
