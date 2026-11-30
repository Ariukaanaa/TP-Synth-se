@echo off
cd /d "%~dp0"

if not exist "class" (
	mkdir "class"
	echo Creation du dossier class
)

echo Compilation...
javac -encoding UTF-8 -d class @compile.list
if errorlevel 1 goto erreur_compilation

echo Execution
java -cp class controlleur.Controller
exit /b %errorlevel%

:erreur_compilation
echo Erreur de compilation
exit /b 1
