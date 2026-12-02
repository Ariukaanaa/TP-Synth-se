package vue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import controlleur.Controller;
import metier.Calque;
import metier.Dessin;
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

    /** Taille visuelle de la poignée de redimensionnement, avant correction du zoom. */
    private static final int TAILLE_POIGNEE = 8;

    /** Bleu commun au contour des calques et à la sélection des traits. */
    private static final Color COULEUR_SELECTION = new Color(32, 99, 197);

    /** Diamètre proposé au démarrage pour l'outil gomme. */
    static final int TAILLE_GOMME_INITIALE = 16;

    /** Les quatre comportements exclusifs disponibles pour la souris. */
    enum Mode { DESSIN, DEPLACEMENT, GOMME, SELECTION }

    /** Toutes les mutations métier passent par cette façade MVC. */
    private final Controller controleur;

    /** Modèle de la pile d'images affichées sous les traits. */
    private final DocumentCalques document;

    /** Modèle vectoriel des traits dessinés au-dessus des images. */
    private final Dessin dessin;

    /** Notification vers PanneauCalque pour actualiser l'état de ses boutons. */
    private final Runnable traitsModifies;

    /** Outil actuellement choisi dans la barre d'outils. */
    private Mode mode = Mode.DESSIN;

    /** Forme du pinceau utilisé pour soustraire une zone aux traits. */
    private BasicStroke gomme = new BasicStroke(TAILLE_GOMME_INITIALE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** Couleur appliquée aux prochains segments. */
    private Color couleurStylo = Color.BLACK;

    /** Largeur et terminaison arrondie du stylo courant. */
    private BasicStroke stylo = new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** Permet de masquer temporairement les traits sans les supprimer. */
    private boolean traitsVisibles = true;

    /** Dimensions logiques non zoomées de la toile. */
    private final Dimension tailleDessin = new Dimension(640, 480);

    /** Facteur d'affichage : 1 correspond à 100 %. */
    private double zoom = 1;

    /** Dernière position traitée par la gomme pendant un glisser. */
    private Point dernierPointGomme;

    /** Dernier point confirmé du tracé polygonal en cours. */
    private Point dernierPoint;

    /** Position de la souris utilisée pour l'aperçu du prochain segment. */
    private Point apercu;

    /** Origine d'un rectangle de sélection en cours. */
    private Point departSelection;

    /** Position précédente pendant le déplacement d'une sélection. */
    private Point departDeplacement;

    /** Point initial de la poignée pendant un redimensionnement. */
    private Point departRedimensionnement;

    /** Rectangle temporaire dessiné pendant une sélection par zone. */
    private Rectangle rectangleSelection;

    /** Limites synchronisées avec la sélection stockée dans le métier. */
    private Rectangle limitesSelection;

    /** Identité de la dernière copie pour augmenter le décalage des collages répétés. */
    private Dessin.CopieTraits derniereCopieCollee;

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
        // Le fond blanc appartient à l'interface; l'export reste transparent.
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(640, 480));
        // Autorise le défilement automatique pendant les glisser-déposer.
        setAutoscrolls(true);

        // Le focus est nécessaire pour les raccourcis clavier du panneau parent.
        setFocusable(true);

        GestionSouris souris = new GestionSouris();
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    /** Change d'outil et termine proprement tous les gestes de l'ancien mode. */
    void changerMode(Mode mode)
    {
        this.mode = mode;

        // Une gomme interrompue ne doit pas relier sa dernière position au prochain clic.
        dernierPointGomme = null;

        // La sélection reste active uniquement tant que son outil est choisi.
        if (mode != Mode.SELECTION)
            annulerSelection();
        // Les outils de précision utilisent un curseur en forme de croix.
        setCursor(Cursor.getPredefinedCursor(mode == Mode.GOMME || mode == Mode.SELECTION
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
    private void agrandir(int largeur, int hauteur)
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
        terminerGesteSelection();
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

    /** Convertit les coordonnées affichées d'un événement en coordonnées logiques. */
    private Point positionDessin(MouseEvent evenement)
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
    private void tracer(Point point)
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
        controleur.annulerSelectionTraits(dessin);
        limitesSelection = null;
        terminerGesteSelection();
        traitsModifies.run();
        repaint();
    }

    /** Efface uniquement les variables temporaires d'un geste de souris. */
    private void terminerGesteSelection()
    {
        departSelection = null;
        departDeplacement = null;
        departRedimensionnement = null;
        controleur.terminerTransformationTraits(dessin);
        rectangleSelection = null;
    }

    /** Indique si l'un des trois gestes possibles de sélection est actif. */
    private boolean gesteSelectionEnCours()
    {
        return departSelection != null || departDeplacement != null || departRedimensionnement != null;
    }

    /** Calcule la poignée du coin inférieur droit avec une taille visuelle constante. */
    private Rectangle poigneeSelection()
    {
        // Diviser par le zoom compense l'échelle appliquée au Graphics2D.
        int taille = Math.max(2, (int) Math.round(TAILLE_POIGNEE / zoom));
        return new Rectangle(limitesSelection.x + limitesSelection.width - taille / 2,
                limitesSelection.y + limitesSelection.height - taille / 2, taille, taille);
    }

    /** Choisit entre ajout, redimensionnement, déplacement ou nouvelle sélection. */
    private void commencerSelection(Point point, boolean additionnelle)
    {
        // Ctrl force la création d'une zone ajoutée à la sélection existante.
        if (additionnelle) {
            departSelection = point;
        // La poignée a priorité sur l'intérieur de la sélection.
        } else if (limitesSelection != null && poigneeSelection().contains(point)) {
            departRedimensionnement = point;
            controleur.commencerRedimensionnementTraits(dessin);
        // Cliquer dans le rectangle prépare un déplacement des formes choisies.
        } else if (limitesSelection != null && limitesSelection.contains(point)) {
            departDeplacement = point;
        // Cliquer ailleurs efface l'ancienne sélection et commence un nouveau rectangle.
        } else {
            annulerSelection();
            departSelection = point;
        }
    }

    /** Demande au modèle un redimensionnement depuis les formes initiales. */
    private void redimensionnerSelection(Point point)
    {
        limitesSelection = controleur.redimensionnerTraits(
                dessin, departRedimensionnement, point);
        if (limitesSelection != null)
            agrandir(limitesSelection.x + limitesSelection.width + 1,
                    limitesSelection.y + limitesSelection.height + 1);
        repaint();
    }

    /** Met à jour le geste de sélection correspondant à l'état courant. */
    private void glisserSelection(Point point)
    {
        if (departRedimensionnement != null) {
            redimensionnerSelection(point);
        } else if (departSelection != null) {
            // Pendant une sélection par zone, seul le rectangle d'aperçu est modifié.
            rectangleSelection = new Rectangle(departSelection);
            rectangleSelection.add(point);
            repaint();
        } else if (departDeplacement != null) {
            // Le modèle applique une translation incrémentale depuis la position précédente.
            int dx = point.x - departDeplacement.x;
            int dy = point.y - departDeplacement.y;
            if (dx != 0 || dy != 0) {
                limitesSelection = controleur.deplacerTraits(dessin, dx, dy);
                if (limitesSelection != null)
                    agrandir(limitesSelection.x + limitesSelection.width + 1,
                            limitesSelection.y + limitesSelection.height + 1);
                repaint();
            }
            // La position courante devient la référence du prochain mouseDragged.
            departDeplacement = point;
        }
    }

    /** Termine le geste, met à jour la sélection métier puis repeint la toile. */
    private void finaliserSelection(Point point)
    {
        glisserSelection(point);
        if (departSelection != null) {
            // Un clic sélectionne le trait le plus haut sous la souris.
            // Un glisser utilise la zone; un clic utilise un petit rayon de tolérance.
            if (point.equals(departSelection)) {
                controleur.selectionnerTrait(dessin, point, 3 / zoom);
            } else {
                controleur.selectionnerTraits(dessin, rectangleSelection);
            }
            limitesSelection = dessin.getLimitesSelection();
        }
        terminerGesteSelection();
        traitsModifies.run();
        repaint();
    }

    /** Demande une copie autonome de la sélection ou de tous les traits. */
    Dessin.CopieTraits copierTraits(boolean tout)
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
    void collerTraits(Dessin.CopieTraits copie)
    {
        // Un collage doit toujours redevenir visible, même si les traits étaient masqués.
        traitsVisibles = true;
        changerMode(Mode.SELECTION);
        annulerSelection();
        // Coller plusieurs fois la même copie augmente progressivement le décalage.
        decalageCollage = copie == derniereCopieCollee ? decalageCollage + 16 : 16;
        derniereCopieCollee = copie;
        limitesSelection = controleur.collerTraits(dessin, copie, decalageCollage);
        agrandir(limitesSelection.x + limitesSelection.width + 1,
                limitesSelection.y + limitesSelection.height + 1);
        // invokeLater attend que Swing ait recalculé la taille avant de faire défiler.
        SwingUtilities.invokeLater(this::montrerSelection);
        traitsModifies.run();
        repaint();
    }

    /** Fait défiler le JScrollPane jusqu'au rectangle de la sélection. */
    private void montrerSelection()
    {
        if (limitesSelection != null) {
            // Les limites logiques sont multipliées par le zoom pour devenir des pixels Swing.
            scrollRectToVisible(new Rectangle((int) Math.floor(limitesSelection.x * zoom),
                    (int) Math.floor(limitesSelection.y * zoom),
                    (int) Math.ceil(limitesSelection.width * zoom),
                    (int) Math.ceil(limitesSelection.height * zoom)));
        }
    }

    /** Retire la dernière forme ajoutée et actualise l'état visuel. */
    void annulerTrait()
    {
        if (contientTraits()) {
            controleur.annulerDernierTrait(dessin);
            limitesSelection = dessin.getLimitesSelection();
            terminerGesteSelection();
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
    private void gommer(Point arrivee)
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
        limitesSelection = dessin.getLimitesSelection();
        traitsModifies.run();
        repaint();
    }

    /** Effectue le rendu complet : calques, halos, traits, aperçus et sélection. */
    @Override
    protected void paintComponent(Graphics g)
    {
        // Laisse JPanel effacer le fond blanc avant de dessiner notre contenu.
        super.paintComponent(g);

        // Une copie du contexte permet de changer zoom et composite sans affecter Swing.
        Graphics2D dessin = (Graphics2D) g.create();

        // Tout le contenu suivant travaille dans les coordonnées logiques de la toile.
        dessin.scale(zoom, zoom);

        // L'ordre croissant dessine le fond avant les calques du premier plan.
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && calque.getOpacite() > 0) {
                // Convertit l'opacité entière du modèle en alpha entre 0 et 1.
                dessin.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, calque.getOpacite() / 100f));
                dessin.drawImage(calque.getImage(), calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee(), null);
            }
        }
        // Le halo est dessiné après les images pour rester visible.
        dessinerHaloCalques(dessin);
        if (traitsVisibles) {
            dessinerTraits(dessin);
            // L'aperçu de ligne n'est pas encore stocké dans le modèle.
            if (dernierPoint != null && apercu != null) {
                dessin.setColor(couleurStylo);
                dessin.setStroke(stylo);
                dessin.draw(new Line2D.Double(dernierPoint, apercu));
            }
            dessinerSelection(dessin);
        }
        // Toute copie de Graphics doit être libérée après le rendu.
        dessin.dispose();
    }

    /** Entoure les calques sélectionnés avec un halo bleu indépendant du zoom. */
    private void dessinerHaloCalques(Graphics2D dessin)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && controleur.estCalqueSelectionne(document, calque)) {
                Rectangle contour = new Rectangle(calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee());
                // Plusieurs contours translucides de largeurs décroissantes créent le halo.
                for (int largeur = 10; largeur >= 4; largeur -= 2) {
                    dessin.setColor(new Color(35, 125, 245, 35));
                    dessin.setStroke(new BasicStroke((float) (largeur / zoom)));
                    dessin.draw(contour);
                }
                // Le dernier contour opaque délimite précisément le calque.
                dessin.setColor(COULEUR_SELECTION);
                dessin.setStroke(new BasicStroke((float) (1 / zoom)));
                dessin.draw(contour);
            }
        }
    }

    /** Dessine les copies en lecture des traits fournies par le modèle. */
    private void dessinerTraits(Graphics2D dessin)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        // L'anticrénelage adoucit les bords des formes vectorielles.
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Dessin.Trait trait : this.dessin.getTraits()) {
            dessin.setColor(trait.getCouleur());
            dessin.fill(trait.getForme());
        }
    }

    /** Dessine la zone temporaire ou les limites finales avec une bordure pointillée. */
    private void dessinerSelection(Graphics2D dessin)
    {
        // Pendant un glisser, le rectangle temporaire remplace les limites du modèle.
        Rectangle limites = rectangleSelection != null ? rectangleSelection : limitesSelection;
        if (limites == null)
            return;
        dessin.setColor(COULEUR_SELECTION);
        // La largeur et les tirets sont compensés pour garder le même aspect à tout zoom.
        float largeur = (float) (1 / zoom);
        dessin.setStroke(new BasicStroke(largeur, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10, new float[] {4 * largeur}, 0));
        dessin.draw(limites);
        // La poignée n'apparaît qu'une fois la sélection terminée.
        if (rectangleSelection == null)
            dessin.fill(poigneeSelection());
    }

    /** Traduit les événements souris en commandes selon l'outil actif. */
    private class GestionSouris extends MouseAdapter
    {
        @Override
        public void mousePressed(MouseEvent evenement)
        {
            // Donne le focus à la toile pour que les raccourcis clavier restent disponibles.
            requestFocusInWindow();
            if (!SwingUtilities.isLeftMouseButton(evenement))
                return;
            // Chaque mode initialise un type de geste différent.
            if (mode == Mode.DEPLACEMENT)
                controleur.commencerDeplacementCalques(document, positionDessin(evenement));
            else if (mode == Mode.GOMME && traitsVisibles)
                gommer(positionDessin(evenement));
            else if (mode == Mode.SELECTION && traitsVisibles)
                commencerSelection(positionDessin(evenement), evenement.isControlDown());
        }

        @Override
        public void mouseReleased(MouseEvent evenement)
        {
            if (SwingUtilities.isLeftMouseButton(evenement)) {
                // Traite une dernière portion de gomme jusqu'au point exact de relâchement.
                if (dernierPointGomme != null && !dernierPointGomme.equals(positionDessin(evenement)))
                    gommer(positionDessin(evenement));
                dernierPointGomme = null;
                // Tous les déplacements, calques ou traits, se terminent ici.
                controleur.terminerDeplacementCalques(document);
                if (gesteSelectionEnCours())
                    finaliserSelection(positionDessin(evenement));
            }
        }

        @Override
        public void mouseClicked(MouseEvent evenement)
        {
            // Le clic droit est un raccourci naturel pour terminer une ligne en cours.
            if (SwingUtilities.isRightMouseButton(evenement))
                terminerTrace();
            else if (mode == Mode.DESSIN && traitsVisibles && SwingUtilities.isLeftMouseButton(evenement))
                tracer(positionDessin(evenement));
        }

        @Override
        public void mouseMoved(MouseEvent evenement)
        {
            // En mode dessin, la souris montre le prochain segment sans l'enregistrer.
            if (dernierPoint != null) {
                apercu = positionDessin(evenement);
                repaint();
            }
            // Le curseur indique visuellement quand la poignée peut être saisie.
            if (mode == Mode.SELECTION) {
                boolean surPoignee = limitesSelection != null && poigneeSelection().contains(positionDessin(evenement));
                setCursor(Cursor.getPredefinedCursor(surPoignee ? Cursor.SE_RESIZE_CURSOR : Cursor.CROSSHAIR_CURSOR));
            }
        }

        @Override
        public void mouseExited(MouseEvent evenement)
        {
            // Aucun aperçu ne doit rester affiché hors de la toile.
            apercu = null;
            repaint();
        }

        @Override
        public void mouseDragged(MouseEvent evenement)
        {
            // La priorité suit le geste qui a effectivement commencé.
            if (dernierPointGomme != null)
                gommer(positionDessin(evenement));
            else if (gesteSelectionEnCours()) {
                glisserSelection(positionDessin(evenement));
                // Garde le pointeur visible lorsque le geste atteint le bord du JScrollPane.
                scrollRectToVisible(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
            }
            else if (controleur.peutDeplacerCalques(document))
            {
                // Le contrôleur applique le déplacement commun à tous les calques choisis.
                controleur.deplacerCalques(document, positionDessin(evenement));

                // Recherche l'extrémité la plus lointaine afin d'agrandir la toile si besoin.
                int largeur = 0;
                int hauteur = 0;
                for (int i = 0; i < document.getNombreCalques(); i++) {
                    Calque calque = document.getCalque(i);
                    if (controleur.estCalqueSelectionne(document, calque)) {
                        largeur = Math.max(largeur, calque.getX() + calque.getLargeurAffichee());
                        hauteur = Math.max(hauteur, calque.getY() + calque.getHauteurAffichee());
                    }
                }
                agrandir(largeur, hauteur);
                repaint();

                scrollRectToVisible(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
            }
        }
    }
}
