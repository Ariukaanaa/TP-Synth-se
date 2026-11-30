package controlleur;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import metier.Extraction;
import metier.Schema;
import vue.Fenetre;

public class Controller
{
    private final Extraction extraction = new Extraction(5);
    private final List<Schema> schemas = new ArrayList<>();
    private BufferedImage source;
    private Rectangle selection ; 


    public BufferedImage ouvrirImage(File fichier) throws IOException
    {
        source = extraction.lireImage(fichier);
        return source;
    }

    public BufferedImage decouper(Rectangle selection)
    {
        if (source == null || selection == null || selection.isEmpty())
            throw new IllegalArgumentException("Trace un rectangle autour du schéma à découper.");
        
        Schema schema = extraction.decouper(source, selection);
        schemas.add(schema);
        return schema.image();
    }

    public BufferedImage imageExtraite(int index) { return schemas.get(index).image(); }

    public BufferedImage enleverFond(int index)
    {
        Schema schema = schemas.get(index);
        extraction.enleverFond(schema);
        return schema.image();
    }

    public Path enregistrer(int index, Path dossier, String largeur, String hauteur) throws IOException
    {
        BufferedImage image = imageExtraite(index);
        if (largeur != null && hauteur != null)
        {
            int pixelsX = lireDimension(largeur);
            int pixelsY = lireDimension(hauteur);
            if ((long) pixelsX * pixelsY > Integer.MAX_VALUE - 8)
                throw new IllegalArgumentException("Les dimensions demandées sont trop grandes.");
            
            try {
                image = extraction.redimensionner(image, pixelsX, pixelsY);
            } catch (OutOfMemoryError e) {
                throw new IllegalArgumentException("Mémoire insuffisante pour ces dimensions.", e);
            }
        }
        return extraction.enregistrer(image, dossier);
    }

    private int lireDimension(String texte)
    {
        try {
            int valeur = Integer.parseInt(texte.strip());
            if (valeur > 0) {
                return valeur;
            }
        } catch (NumberFormatException e) {
            // Un même message couvre les champs vides, non numériques et hors limites.
        }
        throw new IllegalArgumentException("La largeur et la hauteur doivent être des entiers strictement positifs.");
    }

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> new Fenetre().setVisible(true));
    }
}
