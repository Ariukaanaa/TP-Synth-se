package vue;

import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;

/** Valeur de liste regroupant le nom, l'image originale et sa miniature. */
class ImageDisponible
{
    /** Nom présenté à l'utilisateur et repris lors de la création d'un calque. */
    final String nom;

    /** Image en pleine résolution utilisée par le futur calque. */
    final BufferedImage image;

    /** Version réduite calculée une fois pour les affichages successifs. */
    private final ImageIcon miniature;

    /** Prépare immédiatement la miniature lors de l'ajout au catalogue. */
    ImageDisponible(String nom, BufferedImage image)
    {
        this.nom = nom;
        this.image = image;
        miniature = PanneauResultats.creerMiniature(image);
    }

    ImageIcon getMiniature() { return miniature; }
}