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
    /** Liste ordonnée de toutes les surfaces colorées du dessin. */
    private final ArrayList<Trait> traits = new ArrayList<>();

    /** Sous-ensemble de {@link #traits} actuellement sélectionné. */
    private final ArrayList<Trait> selection = new ArrayList<>();

    /** Copies de référence utilisées pendant un redimensionnement interactif. */
    private final ArrayList<Area> formesInitiales = new ArrayList<>();

    /** Boîte englobante actuelle de la sélection. */
    private Rectangle limitesSelection;

    /** Boîte englobante figée au commencement d'un redimensionnement. */
    private Rectangle limitesInitiales;

    /** Ajoute au dessin une forme remplie avec sa couleur. */
    public void ajouterTrait(Area forme, Color couleur)
    {
        // Le constructeur de Trait copie l'Area pour isoler le modèle de l'appelant.
        traits.add(new Trait(forme, couleur));
    }

    /** Indique si le document contient au moins un trait. */
    public boolean contientTraits() { return !traits.isEmpty(); }

    /** Indique si un ou plusieurs traits sont sélectionnés. */
    public boolean contientSelection() { return !selection.isEmpty(); }

    /** Retourne des copies en lecture des traits, dans leur ordre de rendu. */
    public List<Trait> getTraits()
    {
        // Une nouvelle liste et de nouvelles formes empêchent toute mutation depuis la vue.
        ArrayList<Trait> copies = new ArrayList<>();
        for (Trait trait : traits)
            copies.add(trait.copier());
        // La liste retournée ne peut pas non plus recevoir ou perdre des éléments.
        return Collections.unmodifiableList(copies);
    }

    /** Retourne les limites de la sélection, ou {@code null} si elle est vide. */
    public Rectangle getLimitesSelection()
    {
        // Rectangle est mutable : il faut donc renvoyer une copie défensive.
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
        // Fige les limites avant que les mouvements de souris ne commencent.
        limitesInitiales = getLimitesSelection();
        formesInitiales.clear();

        // Chaque forme originale reste intacte pendant le calcul des aperçus successifs.
        for (Trait trait : selection)
            formesInitiales.add(new Area(trait.forme));
    }

    /**
     * Redimensionne la sélection par rapport au point où le geste a commencé.
     * Chaque aperçu repart des formes initiales pour éviter les erreurs cumulées.
     */
    public Rectangle redimensionnerSelection(Point depart, Point arrivee)
    {
        // Une sélection vide ou sans surface ne peut pas être redimensionnée.
        if (limitesInitiales == null || limitesInitiales.width == 0 || limitesInitiales.height == 0)
            return getLimitesSelection();

        // La différence entre les points modifie la largeur et la hauteur initiales.
        int largeur = Math.max(1, limitesInitiales.width + arrivee.x - depart.x);
        int hauteur = Math.max(1, limitesInitiales.height + arrivee.y - depart.y);
        // La transformation travaille autour de l'origine de la boîte englobante.
        AffineTransform transformation = new AffineTransform();
        transformation.translate(limitesInitiales.x, limitesInitiales.y);
        transformation.scale((double) largeur / limitesInitiales.width,
                (double) hauteur / limitesInitiales.height);
        transformation.translate(-limitesInitiales.x, -limitesInitiales.y);

        // Chaque trait transformé correspond à la copie initiale du même indice.
        for (int i = 0; i < selection.size(); i++)
            selection.get(i).forme = formesInitiales.get(i).createTransformedArea(transformation);
        actualiserLimitesSelection();
        return getLimitesSelection();
    }

    /** Déplace la sélection sans autoriser de coordonnées négatives. */
    public Rectangle deplacerSelection(int dx, int dy)
    {
        // null signifie qu'il n'existe rien à déplacer.
        if (limitesSelection == null)
            return null;

        // Limite le décalage afin que la sélection reste dans les coordonnées positives.
        dx = Math.max(-limitesSelection.x, dx);
        dy = Math.max(-limitesSelection.y, dy);
        if (dx != 0 || dy != 0) {
            // Une même translation conserve la disposition relative des traits.
            AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
            for (Trait trait : selection)
                trait.forme.transform(translation);
            // La boîte peut être translatée directement sans recalcul complet.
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
        // Parcourir à l'envers teste d'abord le trait visuellement le plus haut.
        for (int i = traits.size() - 1; i >= 0; i--) {
            Trait trait = traits.get(i);
            if (trait.forme.intersects(point.x - rayon, point.y - rayon, rayon * 2, rayon * 2)) {
                // Un second clic sur un trait déjà choisi le désélectionne.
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
        // La copie permet d'agrandir la zone sans modifier le rectangle de la vue.
        Rectangle zone = new Rectangle(rectangle);

        // Une marge d'un pixel rend la sélection des bords plus tolérante.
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
        // Construit la source selon le mode « tout le dessin » ou « sélection ».
        ArrayList<Trait> source = new ArrayList<>();
        for (Trait trait : traits) {
            if (tout || selection.contains(trait))
                source.add(trait);
        }
        // Une copie vide n'aurait ni limites ni image exploitables.
        if (source.isEmpty())
            throw new IllegalArgumentException("Sélectionne au moins un trait à copier.");
        return new CopieTraits(source);
    }

    /** Supprime du dessin tous les traits sélectionnés. */
    public void supprimerSelection()
    {
        // removeAll utilise les mêmes références que celles de la liste principale.
        traits.removeAll(selection);
        annulerSelection();
    }

    /** Colle une copie avec le décalage demandé et sélectionne le résultat. */
    public Rectangle coller(CopieTraits copie, int decalage)
    {
        // Le résultat du collage devient la nouvelle sélection exclusive.
        annulerSelection();
        Rectangle limitesCopie = copie.getLimites();

        // Garantit à la fois un décalage visible et des coordonnées positives.
        int dx = Math.max(decalage, -limitesCopie.x);
        int dy = Math.max(decalage, -limitesCopie.y);
        // Toutes les formes collées reçoivent la même translation.
        AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
        for (Trait trait : copie.traits) {
            // La copie transformée est une nouvelle entité indépendante de l'original.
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
            // Retire aussi la référence de la sélection si elle y figurait.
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
        // Le rectangle englobant sert de test rapide avant la soustraction coûteuse.
        Rectangle limites = passage.getBounds();
        for (Trait trait : traits) {
            if (trait.forme.intersects(limites))
                // Area.subtract ne retire que la partie traversée par la gomme.
                trait.forme.subtract(passage);
        }
        // Les traits entièrement effacés n'ont plus de raison de rester dans le modèle.
        traits.removeIf(trait -> trait.forme.isEmpty());

        // Nettoie la sélection si l'un de ses traits vient de disparaître.
        selection.retainAll(traits);
        actualiserLimitesSelection();
    }

    /** Produit l'image transparente du dessin aux dimensions de la toile. */
    public BufferedImage creerImage(int largeur, int hauteur)
    {
        // L'utilisateur doit tracer quelque chose avant de demander une image de dessin.
        if (!contientTraits())
            throw new IllegalArgumentException("Trace au moins un segment avant d'enregistrer.");
        // Une image ARGB garde transparent tout pixel non couvert par un trait.
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        // createGraphics doit toujours être associé à dispose.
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
            // La première forme initialise le rectangle; les suivantes l'agrandissent.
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
            // Les formes sont déjà les surfaces pleines produites par le BasicStroke.
            graphique.setColor(trait.couleur);
            graphique.fill(trait.forme);
        }
    }

    /** Valeur en lecture représentant une forme colorée. */
    public static final class Trait
    {
        /** Surface vectorielle remplie qui représente le trait. */
        private Area forme;

        /** Couleur choisie au moment de la création du trait. */
        private final Color couleur;

        /** Copie la forme afin que l'appelant ne conserve aucun accès mutable. */
        private Trait(Area forme, Color couleur)
        {
            this.forme = new Area(forme);
            this.couleur = couleur;
        }

        /** Retourne une copie de la forme pour le rendu. */
        public Shape getForme() { return new Area(forme); }

        /** Retourne la couleur du trait. */
        public Color getCouleur() { return couleur; }

        /** Produit une copie autonome utilisée par le rendu et le presse-papiers. */
        private Trait copier() { return new Trait(forme, couleur); }
    }

    /** Copie autonome de traits utilisée par le presse-papiers local. */
    public static final class CopieTraits
    {
        /** Formes copiées, déconnectées du dessin d'origine. */
        private final ArrayList<Trait> traits = new ArrayList<>();

        /** Rectangle minimal contenant toutes les formes copiées. */
        private final Rectangle limites;

        /** Clone chaque trait et calcule une seule fois les limites de la copie. */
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
            // L'image est ajustée à la taille exacte de la copie.
            BufferedImage image = new BufferedImage(limites.width, limites.height,
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphique = image.createGraphics();
            // Translate les coordonnées absolues afin que la copie commence en (0, 0).
            graphique.translate(-limites.x, -limites.y);
            dessiner(graphique, traits);
            graphique.dispose();
            return image;
        }
    }
}
