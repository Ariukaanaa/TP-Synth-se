#!/bin/sh
if [ ! -d "./class" ]; then
    mkdir class
    echo "Création du dossier class"
fi
echo "Compilation..."
javac -d class @compile.list
if [ $? -eq 0 ]; then
    echo "Exécution"
    java ./vue/Fenetre.java
else
    echo "Erreur de compilation"
    exit 1
fi