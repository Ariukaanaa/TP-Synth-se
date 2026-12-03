package vue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import controlleur.Controller;
import metier.Calque;
import metier.CopieTraits;
import metier.Dessin;
import metier.Trait;
import metier.DocumentCalques;

/**
 * Vue graphique de la toile et gestionnaire des interactions de dessin.
 *
 * Elle convertit les gestes de souris en commandes. Les calques et les traits
 * sont lus pour le rendu, mais toute mutation est transmise au contrôleur.
 */
class ZoneDessin extends JPanel
{
    /** Distance maximale entre deux clics considérés comme une demande de fin de tracé. */
    private static final int TOLERANCE_ARRET = 4;

    /** Bleu commun au contour des calques et à la sélection des traits. */
    private static final Color COULEUR_SELECTION = new Color(32, 99, 197);

    /** Diamètre proposé au démarrage pour l'outil gomme. */
    static final int TAILLE_GOMME_INITIALE = 16;

    /** Toutes les mutations métier passent par cette façade MVC. */
    final Controller controleur;

    /** Modèle de la pile d'images affichées sous les traits. */
    final DocumentCalques document;

    /** Modèle vectoriel des traits dessinés au-dessus des images. */
    private final Dessin dessin;

    /** Notification vers PanneauCalque pour actualiser l'état de ses boutons. */
    private final Runnable traitsModifies;

    /** Responsable du rendu des calques, traits et sélections. */
    private final RenduZoneDessin rendu;

    /** Gestion des gestes et des limites de sélection de traits. */
    final GestionSelectionTraits gestionSelection;

    /** Outil actuellement choisi dans la barre d'outils. */
    ModeDessin mode = ModeDessin.DESSIN;

    /** Forme du pinceau utilisé pour soustraire une zone aux traits. */
    private BasicStroke gomme = new BasicStroke(TAILLE_GOMME_INITIALE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** Couleur appliquée aux prochains segments. */
    private Color couleurStylo = Color.BLACK;

    /** Largeur et terminaison arrondie du stylo courant. */
    private BasicStroke stylo = new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** Permet de masquer temporairement les traits sans les supprimer. */
    boolean traitsVisibles = true;

    /** Dimensions logiques non zoomées de la toile. */
    private final Dimension tailleDessin = new Dimension(640, 480);

    /** Facteur d'affichage : 1 correspond à 100 %. */
    private double zoom = 1;

    /** Dernière position traitée par la gomme pendant un glisser. */
    Point dernierPointGomme;

    /** Dernier point confirmé du tracé polygonal en cours. */
    Point dernierPoint;

    /** Position de la souris utilisée pour l'aperçu du prochain segment. */
    Point apercu;

    /** Identité de la dernière copie pour augmenter le décalage des collages répétés. */
    private CopieTraits derniereCopieCollee;

    /** Décalage en pixels appliqué au prochain collage. */
    private int decalageCollage;

    /** Configure la toile et connecte son gestionnaire de souris. */
    ZoneDessin(Controller controleur, DocumentCalques document, Dessin dessin,
            Runnable traitsModifies)
    {
        this.controleur = controleur;
        this.document = document;
        this.dessin = dessin;
        this.traitsModifies = traitsModifies;
        rendu = new RenduZoneDessin(controleur, document, dessin);
        gestionSelection = new GestionSelectionTraits(this, controleur, dessin, traitsModifies);
        // Le fond blanc appartient à l'interface; l'export reste transparent.
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(640, 480));
        // Autorise le défilement automatique pendant les glisser-déposer.
        setAutoscrolls(true);

        // Le focus est nécessaire pour les raccourcis clavier du panneau parent.
        setFocusable(true);

        GestionSouris souris = new GestionSouris(this);
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    /** Change d'outil et termine proprement tous les gestes de l'ancien mode. */
    void changerMode(ModeDessin mode)
    {
        this.mode = mode;

        // Une gomme interrompue ne doit pas relier sa dernière position au prochain clic.
        dernierPointGomme = null;

        // La sélection reste active uniquement tant que son outil est choisi.
        if (mode != ModeDessin.SELECTION)
            annulerSelection();
        // Les outils de précision utilisent un curseur en forme de croix.
        setCursor(Cursor.getPredefinedCursor(mode == ModeDessin.GOMME || mode == ModeDessin.SELECTION
                || mode == ModeDessin.PIPETTE
                ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        controleur.terminerDeplacementCalques(document);
        terminerTrace();
    }

    /** Agrandit la toile si le calque ajouté dépasse ses dimensions courantes. */
    void afficherCalque(Calque calque)
    {
        agrandir(calque.getX() + calque.getLargeurAffichee(),
                calque.getY() + calque.getHauteurAffichee());
        repaint();
    }

    /** Agrandit la toile logique sans jamais la réduire. */
    void agrandir(int largeur, int hauteur)
    {
        if (largeur > tailleDessin.width || hauteur > tailleDessin.height) {
            tailleDessin.setSize(Math.max(largeur, tailleDessin.width), Math.max(hauteur, tailleDessin.height));
            actualiserTaille();
        }
    }

    /** Applique un nouveau facteur de zoom et annule les aperçus devenus invalides. */
    void changerZoom(double zoom)
    {
        this.zoom = zoom;
        apercu = null;
        dernierPointGomme = null;
        gestionSelection.terminerGesteSelection();
        controleur.terminerDeplacementCalques(document);
        actualiserTaille();
        repaint();
    }

    /** Convertit les dimensions logiques en dimensions Swing zoomées. */
    private void actualiserTaille()
    {
        setPreferredSize(new Dimension((int) Math.ceil(tailleDessin.width * zoom),
                (int) Math.ceil(tailleDessin.height * zoom)));
        // revalidate avertit le JScrollPane qu'il doit recalculer ses barres.
        revalidate();
    }

    /** Retourne les dimensions logiques de la toile pour la sauvegarde du projet. */
    Dimension getTailleDessin()
    {
        return new Dimension(tailleDessin);
    }

    double getZoom() { return zoom; }

    /** Convertit les coordonnées affichées d'un événement en coordonnées logiques. */
    Point positionDessin(MouseEvent evenement)
    {
        // Les événements sont reçus dans la toile affichée, même après défilement.
        return new Point((int) Math.round(evenement.getX() / zoom),
                (int) Math.round(evenement.getY() / zoom));
    }

    /** Modifie la couleur des futurs traits sans changer les traits existants. */
    void changerCouleur(Color couleur)
    {
        couleurStylo = couleur;
        repaint();
    }

    /** Reconstruit le BasicStroke utilisé pour les prochains segments. */
    void changerLargeur(int largeur)
    {
        stylo = new BasicStroke(largeur, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        repaint();
    }

    /** Reconstruit le BasicStroke circulaire utilisé par la gomme. */
    void changerTailleGomme(int taille)
    {
        gomme = new BasicStroke(taille, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** Affiche ou masque le dessin vectoriel sans supprimer ses données. */
    void afficherTraits(boolean visibles)
    {
        traitsVisibles = visibles;
        dernierPointGomme = null;
        annulerSelection();
        terminerTrace();
    }

    /** Ajoute un point au tracé et crée un segment depuis le point précédent. */
    void tracer(Point point)
    {
        // Recliquer près du dernier point termine le tracé au lieu de créer un micro-segment.
        if (dernierPoint != null && dernierPoint.distance(point) <= TOLERANCE_ARRET) {
            terminerTrace();
            return;
        }

        if (dernierPoint != null) {
            // BasicStroke transforme la ligne sans épaisseur en une surface vectorielle pleine.
            Area forme = new Area(stylo.createStrokedShape(new Line2D.Double(dernierPoint, point)));

            // Le contrôleur transmet cette nouvelle surface au modèle Dessin.
            controleur.ajouterTrait(dessin, forme, couleurStylo);
            // La toile s'étend si le nouveau segment dépasse ses anciennes limites.
            Rectangle limites = forme.getBounds();
            agrandir(limites.x + limites.width + 1, limites.y + limites.height + 1);
            traitsModifies.run();
        }
        // Ce point devient l'origine du prochain segment et l'aperçu est remis à zéro.
        dernierPoint = point;
        apercu = null;
        repaint();
    }

    /** Termine la ligne en cours et efface son aperçu. */
    void terminerTrace()
    {
        dernierPoint = null;
        apercu = null;
        repaint();
    }

    /** Relaye l'information utilisée pour activer les commandes de dessin. */
    boolean contientTraits() { return dessin.contientTraits(); }

    /** Relaye l'information utilisée pour activer le bouton Supprimer. */
    boolean contientSelection() { return dessin.contientSelection(); }

    /** Vide la sélection métier et tout l'état visuel du geste. */
    void annulerSelection()
    {
        gestionSelection.annulerSelection();
    }

    boolean gesteSelectionEnCours() { return gestionSelection.gesteEnCours(); }
    void commencerSelection(Point point, boolean additionnelle) { gestionSelection.commencer(point, additionnelle); }
    void glisserSelection(Point point) { gestionSelection.glisser(point); }
    void finaliserSelection(Point point) { gestionSelection.finaliser(point); }

    /** Demande une copie autonome de la sélection ou de tous les traits. */
    CopieTraits copierTraits(boolean tout)
    {
        return controleur.copierTraits(dessin, tout);
    }

    /** Supprime les formes choisies si la sélection n'est pas vide. */
    void supprimerSelection()
    {
        if (contientSelection()) {
            controleur.supprimerTraitsSelectionnes(dessin);
            annulerSelection();
        }
    }

    /** Colle des traits, les sélectionne et les rend visibles à l'écran. */
    void collerTraits(CopieTraits copie)
    {
        // Un collage doit toujours redevenir visible, même si les traits étaient masqués.
        traitsVisibles = true;
        changerMode(ModeDessin.SELECTION);
        annulerSelection();
        // Coller plusieurs fois la même copie augmente progressivement le décalage.
        decalageCollage = copie == derniereCopieCollee ? decalageCollage + 16 : 16;
        derniereCopieCollee = copie;
        Rectangle limites = controleur.collerTraits(dessin, copie, decalageCollage);
        gestionSelection.setLimites(limites);
        agrandir(limites.x + limites.width + 1, limites.y + limites.height + 1);
        // invokeLater attend que Swing ait recalculé la taille avant de faire défiler.
        SwingUtilities.invokeLater(gestionSelection::montrerSelection);
        traitsModifies.run();
        repaint();
    }

    /** Retire la dernière forme ajoutée et actualise l'état visuel. */
    void annulerTrait()
    {
        if (contientTraits()) {
            controleur.annulerDernierTrait(dessin);
            gestionSelection.setLimites(dessin.getLimitesSelection());
            gestionSelection.terminerGesteSelection();
            terminerTrace();
            traitsModifies.run();
        }
    }

    /** Efface tout le dessin après confirmation effectuée par le panneau parent. */
    void effacerTraits()
    {
        controleur.effacerTraits(dessin);
        annulerSelection();
        terminerTrace();
        traitsModifies.run();
    }

    /** Construit la zone parcourue par la gomme puis la transmet au contrôleur. */
    void gommer(Point arrivee)
    {
        Area passage;
        if (dernierPointGomme == null || dernierPointGomme.equals(arrivee)) {
            // Un clic isolé produit un disque centré sous le pointeur.
            double diametre = gomme.getLineWidth();
            double rayon = diametre / 2;
            passage = new Area(new Ellipse2D.Double(arrivee.x - rayon, arrivee.y - rayon,
                    diametre, diametre));
        } else {
            // Relier les positions successives évite les trous quand la souris se déplace vite.
            passage = new Area(gomme.createStrokedShape(new Line2D.Double(dernierPointGomme, arrivee)));
        }
        // La position est mémorisée pour relier le prochain événement de glisser.
        dernierPointGomme = arrivee;

        controleur.gommerTraits(dessin, passage);
        gestionSelection.setLimites(dessin.getLimitesSelection());
        traitsModifies.run();
        repaint();
    }

    /** Effectue le rendu complet : calques, halos, traits, aperçus et sélection. */
    @Override
    protected void paintComponent(Graphics g)
    {
        // Laisse JPanel effacer le fond blanc avant de dessiner notre contenu.
        super.paintComponent(g);
        rendu.dessiner((Graphics2D) g, zoom, traitsVisibles, dernierPoint, apercu,
            couleurStylo, stylo, gestionSelection.getRectangleApercu(),
            gestionSelection.getLimites(), gestionSelection.getPoignee());
    }

    void defilerVers(Rectangle limites) { scrollRectToVisible(limites); }
}
