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
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.ListModel;
import javax.swing.SwingUtilities;

import metier.Calque;
import metier.GestionCalques;

class ZoneDessin extends JPanel
{
    private static final int TOLERANCE_ARRET = 4;
    private static final int TAILLE_POIGNEE = 8;
    private static final Color COULEUR_SELECTION = new Color(32, 99, 197);
    static final int TAILLE_GOMME_INITIALE = 16;

    enum Mode { DESSIN, DEPLACEMENT, GOMME, SELECTION, PIPETTE }

    private final ArrayList<Trait> segments = new ArrayList<>();
    private final ListModel<Calque> calques;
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
    private final ArrayList<Trait> selection = new ArrayList<>();
    private Point departSelection;
    private Point departDeplacement;
    private Point departRedimensionnement;
    private Rectangle limitesInitiales;
    private final ArrayList<Area> formesInitiales = new ArrayList<>();
    private boolean selectionAdditionnelle;
    private Rectangle rectangleSelection;
    private Rectangle limitesSelection;
    private CopieTraits derniereCopieCollee;
    private int decalageCollage;
    private final GestionCalques gestionCalques = new GestionCalques();

    ZoneDessin(ListModel<Calque> calques, Runnable traitsModifies)
    {
        this.calques = calques;
        this.traitsModifies = traitsModifies;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(640, 480));
        setAutoscrolls(true);
        setFocusable(true);

        GestionSouris souris = new GestionSouris();
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    void selectionnerCalques(List<Calque> selection)
    {
        gestionCalques.selectionner(selection);
        repaint();
    }

    void changerMode(Mode mode)
    {
        this.mode = mode;
        dernierPointGomme = null;
        if (mode != Mode.SELECTION)
            annulerSelection();
        setCursor(Cursor.getPredefinedCursor(mode == Mode.GOMME || mode == Mode.SELECTION || mode == Mode.PIPETTE
                ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        gestionCalques.terminerDeplacement();
        terminerTrace();
    }

    void afficherCalque(Calque calque)
    {
        agrandir(calque.getX() + calque.getLargeurAffichee(),
                calque.getY() + calque.getHauteurAffichee());
        repaint();
    }

    void preleverFond(Point point)
    {
        Calque calque = gestionCalques.getCalqueUnique();
        if (calque == null || !calque.estVisible() || calque.getOpacite() == 0)
            throw new IllegalArgumentException("Sélectionne un seul calque visible pour utiliser la pipette.");

        calque.enleverFond(point.x, point.y);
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
        gestionCalques.terminerDeplacement();
        actualiserTaille();
        repaint();
    }

    private void actualiserTaille()
    {
        setPreferredSize(new Dimension((int) Math.ceil(tailleDessin.width * zoom),
                (int) Math.ceil(tailleDessin.height * zoom)));
        revalidate();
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
            segments.add(new Trait(forme, couleurStylo));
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

    boolean contientTraits() { return !segments.isEmpty(); }

    boolean contientSelection() { return !selection.isEmpty(); }

    void annulerSelection()
    {
        selection.clear();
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
        limitesInitiales = null;
        formesInitiales.clear();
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
            limitesInitiales = new Rectangle(limitesSelection);
            for (Trait trait : selection)
                formesInitiales.add(new Area(trait.forme));
        } else if (limitesSelection != null && limitesSelection.contains(point)) {
            departDeplacement = point;
        } else {
            annulerSelection();
            departSelection = point;
        }
        selectionAdditionnelle = additionnelle;
    }

    private void redimensionnerSelection(Point point)
    {
        int largeur = Math.max(1, limitesInitiales.width + point.x - departRedimensionnement.x);
        int hauteur = Math.max(1, limitesInitiales.height + point.y - departRedimensionnement.y);
        AffineTransform transformation = new AffineTransform();
        transformation.translate(limitesInitiales.x, limitesInitiales.y);
        transformation.scale((double) largeur / limitesInitiales.width, (double) hauteur / limitesInitiales.height);
        transformation.translate(-limitesInitiales.x, -limitesInitiales.y);

        // Chaque aperçu repart de la forme d’origine pour éviter les erreurs cumulées.
        for (int i = 0; i < selection.size(); i++)
            selection.get(i).forme = formesInitiales.get(i).createTransformedArea(transformation);
        limitesSelection = calculerLimites(selection);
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
            int dx = Math.max(-limitesSelection.x, point.x - departDeplacement.x);
            int dy = Math.max(-limitesSelection.y, point.y - departDeplacement.y);
            if (dx != 0 || dy != 0) {
                AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
                for (Trait trait : selection)
                    trait.forme.transform(translation);
                limitesSelection.translate(dx, dy);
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
                double rayon = 3 / zoom;
                for (int i = segments.size() - 1; i >= 0; i--) {
                    Trait trait = segments.get(i);
                    if (trait.forme.intersects(point.x - rayon, point.y - rayon, rayon * 2, rayon * 2)) {
                        if (!selection.remove(trait))
                            selection.add(trait);
                        break;
                    }
                }
            } else {
                rectangleSelection.grow(1, 1);
                for (Trait trait : segments) {
                    if (trait.forme.intersects(rectangleSelection)
                            && (!selectionAdditionnelle || !selection.contains(trait)))
                        selection.add(trait);
                }
            }
            limitesSelection = calculerLimites(selection);
        }
        terminerGesteSelection();
        traitsModifies.run();
        repaint();
    }

    private static Rectangle calculerLimites(ArrayList<Trait> traits)
    {
        Rectangle limites = null;
        for (Trait trait : traits) {
            if (limites == null)
                limites = trait.forme.getBounds();
            else
                limites.add(trait.forme.getBounds());
        }
        return limites;
    }

    CopieTraits copierTraits(boolean tout)
    {
        ArrayList<Trait> source = new ArrayList<>();
        for (Trait trait : segments) {
            if (tout || selection.contains(trait))
                source.add(trait);
        }
        if (source.isEmpty())
            throw new IllegalArgumentException("Sélectionne au moins un trait à copier.");
        return new CopieTraits(source);
    }

    void supprimerSelection()
    {
        if (contientSelection()) {
            segments.removeAll(selection);
            annulerSelection();
        }
    }

    void collerTraits(CopieTraits copie)
    {
        traitsVisibles = true;
        changerMode(Mode.SELECTION);
        annulerSelection();
        decalageCollage = copie == derniereCopieCollee ? decalageCollage + 16 : 16;
        derniereCopieCollee = copie;
        int dx = Math.max(decalageCollage, -copie.limites.x);
        int dy = Math.max(decalageCollage, -copie.limites.y);
        AffineTransform translation = AffineTransform.getTranslateInstance(dx, dy);
        for (Trait trait : copie.traits) {
            Trait nouveau = new Trait(trait.forme.createTransformedArea(translation), trait.couleur);
            segments.add(nouveau);
            selection.add(nouveau);
        }
        limitesSelection = calculerLimites(selection);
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
            selection.remove(segments.remove(segments.size() - 1));
            limitesSelection = calculerLimites(selection);
            terminerGesteSelection();
            terminerTrace();
            traitsModifies.run();
        }
    }

    void effacerTraits()
    {
        segments.clear();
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

        // La gomme enlève seulement la zone parcourue dans les traits.
        Rectangle limites = passage.getBounds();
        for (Trait segment : segments) {
            if (segment.forme.intersects(limites))
                segment.forme.subtract(passage);
        }
        segments.removeIf(segment -> segment.forme.isEmpty());
        traitsModifies.run();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);
        Graphics2D dessin = (Graphics2D) g.create();
        dessin.scale(zoom, zoom);
        for (int i = 0; i < calques.getSize(); i++) {
            Calque calque = calques.getElementAt(i);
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
        for (int i = 0; i < calques.getSize(); i++) {
            Calque calque = calques.getElementAt(i);
            if (calque.estVisible() && gestionCalques.estSelectionne(calque)) {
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
        dessinerTraits(dessin, segments);
    }

    private static void dessinerTraits(Graphics2D dessin, ArrayList<Trait> traits)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Trait segment : traits) {
            dessin.setColor(segment.couleur);
            dessin.fill(segment.forme);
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

    BufferedImage creerImageDessin()
    {
        if (!contientTraits())
            throw new IllegalArgumentException("Trace au moins un segment avant d’enregistrer.");

        // L’export utilise la toile entière et partage uniquement le rendu des traits.
        BufferedImage image = new BufferedImage(tailleDessin.width, tailleDessin.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = image.createGraphics();
        dessinerTraits(dessin);
        dessin.dispose();
        return image;
    }

    private static class Trait
    {
        private Area forme;
        private final Color couleur;

        Trait(Area forme, Color couleur)
        {
            this.forme = forme;
            this.couleur = couleur;
        }
    }

    static class CopieTraits
    {
        private final ArrayList<Trait> traits = new ArrayList<>();
        private final Rectangle limites;

        CopieTraits(ArrayList<Trait> source)
        {
            // La copie reste intacte si les traits originaux sont déplacés ou gommés.
            for (Trait trait : source)
                traits.add(new Trait(new Area(trait.forme), trait.couleur));
            limites = calculerLimites(traits);
        }

        BufferedImage creerImage()
        {
            BufferedImage image = new BufferedImage(limites.width, limites.height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D dessin = image.createGraphics();
            dessin.translate(-limites.x, -limites.y);
            dessinerTraits(dessin, traits);
            dessin.dispose();
            return image;
        }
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
                gestionCalques.commencerDeplacement(positionDessin(evenement));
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
                gestionCalques.terminerDeplacement();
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
            else if (mode == Mode.PIPETTE && SwingUtilities.isLeftMouseButton(evenement)) {
                try {
                    preleverFond(new Point((int) Math.floor(evenement.getX() / zoom),
                            (int) Math.floor(evenement.getY() / zoom)));
                } catch (IllegalArgumentException e) {
                    JOptionPane.showMessageDialog(ZoneDessin.this, e.getMessage(),
                            "Pipette", JOptionPane.WARNING_MESSAGE);
                }
            }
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
            else if (gestionCalques.peutDeplacer())
            {
                gestionCalques.deplacer(positionDessin(evenement));

                int largeur = 0;
                int hauteur = 0;
                for (int i = 0; i < calques.getSize(); i++) {
                    Calque calque = calques.getElementAt(i);
                    if (gestionCalques.estSelectionne(calque)) {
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
