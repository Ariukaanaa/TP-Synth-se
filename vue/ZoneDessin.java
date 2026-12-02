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
    private static final int TOLERANCE_ARRET = 4;
    private static final int TAILLE_POIGNEE = 8;
    private static final Color COULEUR_SELECTION = new Color(32, 99, 197);
    static final int TAILLE_GOMME_INITIALE = 16;

    enum Mode { DESSIN, DEPLACEMENT, GOMME, SELECTION }

    private final Controller controleur;
    private final DocumentCalques document;
    private final Dessin dessin;
    private final Runnable traitsModifies;
    private Mode mode = Mode.DESSIN;
    private BasicStroke gomme = new BasicStroke(TAILLE_GOMME_INITIALE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private Color couleurStylo = Color.BLACK;
    private BasicStroke stylo = new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private boolean traitsVisibles = true;
    private final Dimension tailleDessin = new Dimension(640, 480);
    private double zoom = 1;
    private Point dernierPointGomme;
    private Point dernierPoint;
    private Point apercu;
    private Point departSelection;
    private Point departDeplacement;
    private Point departRedimensionnement;
    private Rectangle rectangleSelection;
    private Rectangle limitesSelection;
    private Dessin.CopieTraits derniereCopieCollee;
    private int decalageCollage;

    ZoneDessin(Controller controleur, DocumentCalques document, Dessin dessin,
            Runnable traitsModifies)
    {
        this.controleur = controleur;
        this.document = document;
        this.dessin = dessin;
        this.traitsModifies = traitsModifies;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(640, 480));
        setAutoscrolls(true);
        setFocusable(true);

        GestionSouris souris = new GestionSouris();
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    void changerMode(Mode mode)
    {
        this.mode = mode;
        dernierPointGomme = null;
        if (mode != Mode.SELECTION)
            annulerSelection();
        setCursor(Cursor.getPredefinedCursor(mode == Mode.GOMME || mode == Mode.SELECTION
                ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        controleur.terminerDeplacementCalques(document);
        terminerTrace();
    }

    void afficherCalque(Calque calque)
    {
        agrandir(calque.getX() + calque.getLargeurAffichee(),
                calque.getY() + calque.getHauteurAffichee());
        repaint();
    }

    private void agrandir(int largeur, int hauteur)
    {
        if (largeur > tailleDessin.width || hauteur > tailleDessin.height) {
            tailleDessin.setSize(Math.max(largeur, tailleDessin.width), Math.max(hauteur, tailleDessin.height));
            actualiserTaille();
        }
    }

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

    private void actualiserTaille()
    {
        setPreferredSize(new Dimension((int) Math.ceil(tailleDessin.width * zoom),
                (int) Math.ceil(tailleDessin.height * zoom)));
        revalidate();
    }

    /** Retourne les dimensions logiques de la toile pour la sauvegarde du projet. */
    Dimension getTailleDessin()
    {
        return new Dimension(tailleDessin);
    }

    private Point positionDessin(MouseEvent evenement)
    {
        // Les événements sont reçus dans la toile affichée, même après défilement.
        return new Point((int) Math.round(evenement.getX() / zoom),
                (int) Math.round(evenement.getY() / zoom));
    }

    void changerCouleur(Color couleur)
    {
        couleurStylo = couleur;
        repaint();
    }

    void changerLargeur(int largeur)
    {
        stylo = new BasicStroke(largeur, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        repaint();
    }

    void changerTailleGomme(int taille)
    {
        gomme = new BasicStroke(taille, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    void afficherTraits(boolean visibles)
    {
        traitsVisibles = visibles;
        dernierPointGomme = null;
        annulerSelection();
        terminerTrace();
    }

    private void tracer(Point point)
    {
        if (dernierPoint != null && dernierPoint.distance(point) <= TOLERANCE_ARRET) {
            terminerTrace();
            return;
        }

        if (dernierPoint != null) {
            Area forme = new Area(stylo.createStrokedShape(new Line2D.Double(dernierPoint, point)));
            controleur.ajouterTrait(dessin, forme, couleurStylo);
            Rectangle limites = forme.getBounds();
            agrandir(limites.x + limites.width + 1, limites.y + limites.height + 1);
            traitsModifies.run();
        }
        dernierPoint = point;
        apercu = null;
        repaint();
    }

    void terminerTrace()
    {
        dernierPoint = null;
        apercu = null;
        repaint();
    }

    boolean contientTraits() { return dessin.contientTraits(); }

    boolean contientSelection() { return dessin.contientSelection(); }

    void annulerSelection()
    {
        controleur.annulerSelectionTraits(dessin);
        limitesSelection = null;
        terminerGesteSelection();
        traitsModifies.run();
        repaint();
    }

    private void terminerGesteSelection()
    {
        departSelection = null;
        departDeplacement = null;
        departRedimensionnement = null;
        controleur.terminerTransformationTraits(dessin);
        rectangleSelection = null;
    }

    private boolean gesteSelectionEnCours()
    {
        return departSelection != null || departDeplacement != null || departRedimensionnement != null;
    }

    private Rectangle poigneeSelection()
    {
        int taille = Math.max(2, (int) Math.round(TAILLE_POIGNEE / zoom));
        return new Rectangle(limitesSelection.x + limitesSelection.width - taille / 2,
                limitesSelection.y + limitesSelection.height - taille / 2, taille, taille);
    }

    private void commencerSelection(Point point, boolean additionnelle)
    {
        if (additionnelle) {
            departSelection = point;
        } else if (limitesSelection != null && poigneeSelection().contains(point)) {
            departRedimensionnement = point;
            controleur.commencerRedimensionnementTraits(dessin);
        } else if (limitesSelection != null && limitesSelection.contains(point)) {
            departDeplacement = point;
        } else {
            annulerSelection();
            departSelection = point;
        }
    }

    private void redimensionnerSelection(Point point)
    {
        limitesSelection = controleur.redimensionnerTraits(
                dessin, departRedimensionnement, point);
        if (limitesSelection != null)
            agrandir(limitesSelection.x + limitesSelection.width + 1,
                    limitesSelection.y + limitesSelection.height + 1);
        repaint();
    }

    private void glisserSelection(Point point)
    {
        if (departRedimensionnement != null) {
            redimensionnerSelection(point);
        } else if (departSelection != null) {
            rectangleSelection = new Rectangle(departSelection);
            rectangleSelection.add(point);
            repaint();
        } else if (departDeplacement != null) {
            int dx = point.x - departDeplacement.x;
            int dy = point.y - departDeplacement.y;
            if (dx != 0 || dy != 0) {
                limitesSelection = controleur.deplacerTraits(dessin, dx, dy);
                if (limitesSelection != null)
                    agrandir(limitesSelection.x + limitesSelection.width + 1,
                            limitesSelection.y + limitesSelection.height + 1);
                repaint();
            }
            departDeplacement = point;
        }
    }

    private void finaliserSelection(Point point)
    {
        glisserSelection(point);
        if (departSelection != null) {
            // Un clic sélectionne le trait le plus haut sous la souris.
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

    Dessin.CopieTraits copierTraits(boolean tout)
    {
        return controleur.copierTraits(dessin, tout);
    }

    void supprimerSelection()
    {
        if (contientSelection()) {
            controleur.supprimerTraitsSelectionnes(dessin);
            annulerSelection();
        }
    }

    void collerTraits(Dessin.CopieTraits copie)
    {
        traitsVisibles = true;
        changerMode(Mode.SELECTION);
        annulerSelection();
        decalageCollage = copie == derniereCopieCollee ? decalageCollage + 16 : 16;
        derniereCopieCollee = copie;
        limitesSelection = controleur.collerTraits(dessin, copie, decalageCollage);
        agrandir(limitesSelection.x + limitesSelection.width + 1,
                limitesSelection.y + limitesSelection.height + 1);
        SwingUtilities.invokeLater(this::montrerSelection);
        traitsModifies.run();
        repaint();
    }

    private void montrerSelection()
    {
        if (limitesSelection != null) {
            scrollRectToVisible(new Rectangle((int) Math.floor(limitesSelection.x * zoom),
                    (int) Math.floor(limitesSelection.y * zoom),
                    (int) Math.ceil(limitesSelection.width * zoom),
                    (int) Math.ceil(limitesSelection.height * zoom)));
        }
    }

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

    void effacerTraits()
    {
        controleur.effacerTraits(dessin);
        annulerSelection();
        terminerTrace();
        traitsModifies.run();
    }

    private void gommer(Point arrivee)
    {
        Area passage;
        if (dernierPointGomme == null || dernierPointGomme.equals(arrivee)) {
            double diametre = gomme.getLineWidth();
            double rayon = diametre / 2;
            passage = new Area(new Ellipse2D.Double(arrivee.x - rayon, arrivee.y - rayon,
                    diametre, diametre));
        } else {
            // Relier les positions successives évite les trous quand la souris se déplace vite.
            passage = new Area(gomme.createStrokedShape(new Line2D.Double(dernierPointGomme, arrivee)));
        }
        dernierPointGomme = arrivee;

        controleur.gommerTraits(dessin, passage);
        limitesSelection = dessin.getLimitesSelection();
        traitsModifies.run();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);
        Graphics2D dessin = (Graphics2D) g.create();
        dessin.scale(zoom, zoom);
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && calque.getOpacite() > 0) {
                dessin.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, calque.getOpacite() / 100f));
                dessin.drawImage(calque.getImage(), calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee(), null);
            }
        }
        dessinerHaloCalques(dessin);
        if (traitsVisibles) {
            dessinerTraits(dessin);
            if (dernierPoint != null && apercu != null) {
                dessin.setColor(couleurStylo);
                dessin.setStroke(stylo);
                dessin.draw(new Line2D.Double(dernierPoint, apercu));
            }
            dessinerSelection(dessin);
        }
        dessin.dispose();
    }

    private void dessinerHaloCalques(Graphics2D dessin)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && controleur.estCalqueSelectionne(document, calque)) {
                Rectangle contour = new Rectangle(calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee());
                for (int largeur = 10; largeur >= 4; largeur -= 2) {
                    dessin.setColor(new Color(35, 125, 245, 35));
                    dessin.setStroke(new BasicStroke((float) (largeur / zoom)));
                    dessin.draw(contour);
                }
                dessin.setColor(COULEUR_SELECTION);
                dessin.setStroke(new BasicStroke((float) (1 / zoom)));
                dessin.draw(contour);
            }
        }
    }

    private void dessinerTraits(Graphics2D dessin)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Dessin.Trait trait : this.dessin.getTraits()) {
            dessin.setColor(trait.getCouleur());
            dessin.fill(trait.getForme());
        }
    }

    private void dessinerSelection(Graphics2D dessin)
    {
        Rectangle limites = rectangleSelection != null ? rectangleSelection : limitesSelection;
        if (limites == null)
            return;
        dessin.setColor(COULEUR_SELECTION);
        float largeur = (float) (1 / zoom);
        dessin.setStroke(new BasicStroke(largeur, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10, new float[] {4 * largeur}, 0));
        dessin.draw(limites);
        if (rectangleSelection == null)
            dessin.fill(poigneeSelection());
    }

    private class GestionSouris extends MouseAdapter
    {
        @Override
        public void mousePressed(MouseEvent evenement)
        {
            requestFocusInWindow();
            if (!SwingUtilities.isLeftMouseButton(evenement))
                return;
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
                if (dernierPointGomme != null && !dernierPointGomme.equals(positionDessin(evenement)))
                    gommer(positionDessin(evenement));
                dernierPointGomme = null;
                controleur.terminerDeplacementCalques(document);
                if (gesteSelectionEnCours())
                    finaliserSelection(positionDessin(evenement));
            }
        }

        @Override
        public void mouseClicked(MouseEvent evenement)
        {
            if (SwingUtilities.isRightMouseButton(evenement))
                terminerTrace();
            else if (mode == Mode.DESSIN && traitsVisibles && SwingUtilities.isLeftMouseButton(evenement))
                tracer(positionDessin(evenement));
        }

        @Override
        public void mouseMoved(MouseEvent evenement)
        {
            if (dernierPoint != null) {
                apercu = positionDessin(evenement);
                repaint();
            }
            if (mode == Mode.SELECTION) {
                boolean surPoignee = limitesSelection != null && poigneeSelection().contains(positionDessin(evenement));
                setCursor(Cursor.getPredefinedCursor(surPoignee ? Cursor.SE_RESIZE_CURSOR : Cursor.CROSSHAIR_CURSOR));
            }
        }

        @Override
        public void mouseExited(MouseEvent evenement)
        {
            apercu = null;
            repaint();
        }

        @Override
        public void mouseDragged(MouseEvent evenement)
        {
            if (dernierPointGomme != null)
                gommer(positionDessin(evenement));
            else if (gesteSelectionEnCours()) {
                glisserSelection(positionDessin(evenement));
                scrollRectToVisible(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
            }
            else if (controleur.peutDeplacerCalques(document))
            {
                controleur.deplacerCalques(document, positionDessin(evenement));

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
