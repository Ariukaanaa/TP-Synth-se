#!/bin/sh
if [ ! -d "./class" ]; then
    mkdir class
    echo "Création du dossier class"
fi
echo "Compilation..."
javac -encoding UTF-8 -d class @compile.list
if [ $? -eq 0 ]; then
    echo "Exécution"
    java -cp class controlleur.Controller
else
    echo "Erreur de compilation"
    exit 1
fi
