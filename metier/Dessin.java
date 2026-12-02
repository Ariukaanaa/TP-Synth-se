package metier;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Modèle métier du dessin vectoriel tracé au-dessus des calques.
 *
 * Il possède les formes, leur couleur et la sélection courante. Les objets
 * retournés à la vue sont des copies afin qu'elle puisse les afficher sans
 * modifier directement l'état du modèle.
 */
public class Dessin
{
    private final ArrayList<Trait> traits = new ArrayList<>();
    private final ArrayList<Trait> selection = new ArrayList<>();
    private final ArrayList<Area> formesInitiales = new ArrayList<>();
    private Rectangle limitesSelection;
    private Rectangle limitesInitiales;

    /** Ajoute au dessin une forme remplie avec sa couleur. */
    public void ajouterTrait(Area forme, Color couleur)
    {
        traits.add(new Trait(forme, couleur));
    }

    /** Indique si le document contient au moins un trait. */
    public boolean contientTraits() { return !traits.isEmpty(); }

    /** Indique si un ou plusieurs traits sont sélectionnés. */
    public boolean contientSelection() { return !selection.isEmpty(); }

    /** Retourne des copies en lecture des traits, dans leur ordre de rendu. */
    public List<Trait> getTraits()
    {
        ArrayList<Trait> copies = new ArrayList<>();
        for (Trait trait : traits)
            copies.add(trait.copier());
        return Collections.unmodifiableList(copies);
    }

    /** Retourne les limites de la sélection, ou {@code null} si elle est vide. */
    public Rectangle getLimitesSelection()
    {
        return limitesSelection == null ? null : new Rectangle(limitesSelection);
    }

    /** Désélectionne tous les traits et annule une transformation en attente. */
    public void annulerSelection()
    {
        selection.clear();
        limitesSelection = null;
        terminerTransformation();
    }

    /** Mémorise les formes de départ d'un redimensionnement. */
    public void commencerRedimensionnement()
    {
        limitesInitiales = getLimitesSelection();
        formesInitiales.clear();
        for (Trait trait : selection)
            formesInitiales.add(new Area(trait.forme));
    }

    /**
     * Redimensionne la sélection par rapport au point où le geste a commencé.
     * Chaque aperçu repart des formes initiales pour éviter les erreurs cumulées.
     */
    public Rectangle redimensionnerSelection(Point depart, Point arrivee)
    {
        if (limitesInitiales == null || limitesInitiales.width == 0 || limitesInitiales.height == 0)
            return getLimitesSelection();

        int largeur = Math.max(1, limitesInitiales.width + arrivee.x - depart.x);
        int hauteur = Math.max(1, limitesInitiales.height + arrivee.y - depart.y);
        AffineTransform transformation = new AffineTransform();
        transformation.translate(limitesInitiales.x, limitesInitiales.y);
        transformation.scale((double) largeur / limitesInitiales.width,
                (double) hauteur / limitesInitiales.height);
        transformation.translate(-limitesInitiales.x, -limitesInitiales.y);

        for (int i = 0; i < selection.size(); i++)
            selection.get(i).forme = formesInitiales.get(i).createTransformedArea(transformation);
        actualiserLimitesSelection();
        return getLimitesSelection();
    }

    /** Déplace la sélection sans autoriser de coordonnées négatives. */
    public Rectangle deplacerSelection(int dx, int dy)
    {
        if (limitesSelection == null)
            return null;
        dx = Math.max(-limitesSelection.x, dx);
        dy = Math.max(-limitesSelection.y, dy);
        if (dx != 0 || dy != 0) {
            AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
            for (Trait trait : selection)
                trait.forme.transform(translation);
            limitesSelection.translate(dx, dy);
        }
        return getLimitesSelection();
    }

    /** Oublie les formes temporaires utilisées pendant une transformation. */
    public void terminerTransformation()
    {
        limitesInitiales = null;
        formesInitiales.clear();
    }

    /** Active ou désactive le trait le plus haut situé sous le point. */
    public void selectionnerAuPoint(Point point, double rayon)
    {
        for (int i = traits.size() - 1; i >= 0; i--) {
            Trait trait = traits.get(i);
            if (trait.forme.intersects(point.x - rayon, point.y - rayon, rayon * 2, rayon * 2)) {
                if (!selection.remove(trait))
                    selection.add(trait);
                break;
            }
        }
        actualiserLimitesSelection();
    }

    /** Ajoute à la sélection les traits qui croisent le rectangle. */
    public void selectionnerDans(Rectangle rectangle)
    {
        Rectangle zone = new Rectangle(rectangle);
        zone.grow(1, 1);
        for (Trait trait : traits) {
            if (trait.forme.intersects(zone) && !selection.contains(trait))
                selection.add(trait);
        }
        actualiserLimitesSelection();
    }

    /** Crée une copie autonome de la sélection ou de tous les traits. */
    public CopieTraits copier(boolean tout)
    {
        ArrayList<Trait> source = new ArrayList<>();
        for (Trait trait : traits) {
            if (tout || selection.contains(trait))
                source.add(trait);
        }
        if (source.isEmpty())
            throw new IllegalArgumentException("Sélectionne au moins un trait à copier.");
        return new CopieTraits(source);
    }

    /** Supprime du dessin tous les traits sélectionnés. */
    public void supprimerSelection()
    {
        traits.removeAll(selection);
        annulerSelection();
    }

    /** Colle une copie avec le décalage demandé et sélectionne le résultat. */
    public Rectangle coller(CopieTraits copie, int decalage)
    {
        annulerSelection();
        Rectangle limitesCopie = copie.getLimites();
        int dx = Math.max(decalage, -limitesCopie.x);
        int dy = Math.max(decalage, -limitesCopie.y);
        AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
        for (Trait trait : copie.traits) {
            Trait nouveau = new Trait(trait.forme.createTransformedArea(translation), trait.couleur);
            traits.add(nouveau);
            selection.add(nouveau);
        }
        actualiserLimitesSelection();
        return getLimitesSelection();
    }

    /** Retire le dernier trait ajouté. */
    public void annulerDernierTrait()
    {
        if (!traits.isEmpty()) {
            selection.remove(traits.remove(traits.size() - 1));
            actualiserLimitesSelection();
            terminerTransformation();
        }
    }

    /** Efface tous les traits et la sélection. */
    public void effacer()
    {
        traits.clear();
        annulerSelection();
    }

    /** Soustrait la surface parcourue par la gomme de chaque trait. */
    public void gommer(Area passage)
    {
        Rectangle limites = passage.getBounds();
        for (Trait trait : traits) {
            if (trait.forme.intersects(limites))
                trait.forme.subtract(passage);
        }
        traits.removeIf(trait -> trait.forme.isEmpty());
        selection.retainAll(traits);
        actualiserLimitesSelection();
    }

    /** Produit l'image transparente du dessin aux dimensions de la toile. */
    public BufferedImage creerImage(int largeur, int hauteur)
    {
        if (!contientTraits())
            throw new IllegalArgumentException("Trace au moins un segment avant d'enregistrer.");
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphique = image.createGraphics();
        dessiner(graphique, traits);
        graphique.dispose();
        return image;
    }

    /** Recalcule le rectangle englobant des traits sélectionnés. */
    private void actualiserLimitesSelection()
    {
        limitesSelection = calculerLimites(selection);
    }

    /** Calcule le rectangle englobant d'une collection de traits. */
    private static Rectangle calculerLimites(List<Trait> source)
    {
        Rectangle limites = null;
        for (Trait trait : source) {
            if (limites == null)
                limites = trait.forme.getBounds();
            else
                limites.add(trait.forme.getBounds());
        }
        return limites;
    }

    /** Dessine une collection de traits dans un contexte graphique. */
    private static void dessiner(Graphics2D graphique, List<Trait> source)
    {
        for (Trait trait : source) {
            graphique.setColor(trait.couleur);
            graphique.fill(trait.forme);
        }
    }

    /** Valeur en lecture représentant une forme colorée. */
    public static final class Trait
    {
        private Area forme;
        private final Color couleur;

        private Trait(Area forme, Color couleur)
        {
            this.forme = new Area(forme);
            this.couleur = couleur;
        }

        /** Retourne une copie de la forme pour le rendu. */
        public Shape getForme() { return new Area(forme); }

        /** Retourne la couleur du trait. */
        public Color getCouleur() { return couleur; }

        private Trait copier() { return new Trait(forme, couleur); }
    }

    /** Copie autonome de traits utilisée par le presse-papiers local. */
    public static final class CopieTraits
    {
        private final ArrayList<Trait> traits = new ArrayList<>();
        private final Rectangle limites;

        private CopieTraits(List<Trait> source)
        {
            for (Trait trait : source)
                traits.add(trait.copier());
            limites = calculerLimites(traits);
        }

        /** Retourne les limites de la copie. */
        public Rectangle getLimites() { return new Rectangle(limites); }

        /** Crée une image transparente ajustée au contenu copié. */
        public BufferedImage creerImage()
        {
            BufferedImage image = new BufferedImage(limites.width, limites.height,
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphique = image.createGraphics();
            graphique.translate(-limites.x, -limites.y);
            dessiner(graphique, traits);
            graphique.dispose();
            return image;
        }
    }
}
