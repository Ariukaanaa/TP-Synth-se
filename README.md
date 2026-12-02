# Lancement de l'application & utilisation

## Architecture MVC

- `metier` contient les données et les traitements. `DocumentCalques` possède
  la pile de calques et `Dessin` possède les traits vectoriels, leur sélection
  et leurs transformations.
- `controlleur.Controller` est la façade utilisée par les vues. Une action
  utilisateur qui modifie le métier passe par ce contrôleur.
- `vue` contient les composants Swing, leur état visuel et le rendu. Les vues
  peuvent lire le modèle pour l'afficher, mais ne modifient pas directement les
  objets métier.

Les projets sont enregistrés dans des fichiers numérotés `.calque`. Chaque
fichier conserve séparément les images, leur ordre, leur nom, leur position,
leur opacité, leur échelle et leur visibilité, ainsi que le dessin transparent.
Un aperçu composite permet aussi de réimporter le projet comme image.

## Comment compiler et lancer l'application
### Sur linux 
Il suffit de faire les commandes suivantes :
Dans le dossier racine [TP-Synth-se]
```bash
chmod +x ./run.sh
./run.sh
```

### Sur Windows
Il suffit de faire les commandes suivantes également
Toujours dans le dossier racine [TP-Synth-se]
Dans le CMD
```bat
run.bat
```

Dans powershell
```powershell
.\run.bat
```
