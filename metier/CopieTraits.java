package metier;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Copie autonome de traits utilisée par le presse-papiers local. */
public final class CopieTraits
{
    /** Formes copiées, déconnectées du dessin d'origine. */
    final ArrayList<Trait> traits = new ArrayList<>();

    /** Rectangle minimal contenant toutes les formes copiées. */
    private final Rectangle limites;

    /** Clone chaque trait et calcule une seule fois les limites de la copie. */
    CopieTraits(List<Trait> source)
    {
        for (Trait trait : source)
            traits.add(trait.copier());
        limites = Dessin.calculerLimites(traits);
    }

    /** Retourne les limites de la copie. */
    public Rectangle getLimites() { return new Rectangle(limites); }

    /** Crée une image transparente ajustée au contenu copié. */
    public BufferedImage creerImage()
    {
        // L'image est ajustée à la taille exacte de la copie.
        BufferedImage image = new BufferedImage(limites.width, limites.height,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphique = image.createGraphics();
        // Translate les coordonnées absolues afin que la copie commence en (0, 0).
        graphique.translate(-limites.x, -limites.y);
        Dessin.dessiner(graphique, traits);
        graphique.dispose();
        return image;
    }
}