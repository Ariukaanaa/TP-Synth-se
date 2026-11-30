package vue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

import javax.swing.JPanel;
import javax.swing.ListModel;
import javax.swing.SwingUtilities;

import metier.Calque;

class ZoneDessin extends JPanel
{
    private static final int TOLERANCE_ARRET = 4;
    private final ArrayList<Line2D.Double> segments = new ArrayList<>();
    private final ListModel<Calque> calques;
    private final Runnable traitsModifies;
    private boolean modeDeplacement;
    private Point dernierPoint;
    private Point apercu;
    private Calque calqueSelectionne;
    private Point decalageSouris;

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

    void selectionnerCalque(Calque calque)
    {
        calqueSelectionne = calque;
        decalageSouris = null;
    }

    void setModeDeplacement(boolean actif)
    {
        modeDeplacement = actif;
        decalageSouris = null;
        terminerTrace();
    }

    void afficherCalque(Calque calque)
    {
        agrandir(calque.getX() + calque.getImage().getWidth(),
                calque.getY() + calque.getImage().getHeight());
        repaint();
    }

    private void agrandir(int largeur, int hauteur)
    {
        Dimension taille = getPreferredSize();
        if (largeur > taille.width || hauteur > taille.height) {
            setPreferredSize(new Dimension(Math.max(largeur, taille.width), Math.max(hauteur, taille.height)));
            revalidate();
        }
    }

    private void tracer(Point point)
    {
        if (dernierPoint != null && dernierPoint.distance(point) <= TOLERANCE_ARRET) {
            terminerTrace();
            return;
        }

        if (dernierPoint != null) {
            segments.add(new Line2D.Double(dernierPoint, point));
            // Deux pixels de marge permettent de conserver l’extrémité du trait.
            agrandir(point.x + 2, point.y + 2);
            agrandir(dernierPoint.x + 2, dernierPoint.y + 2);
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

    void annulerTrait()
    {
        if (contientTraits()) {
            segments.remove(segments.size() - 1);
            terminerTrace();
            traitsModifies.run();
        }
    }

    void effacerTraits()
    {
        segments.clear();
        terminerTrace();
        traitsModifies.run();
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        super.paintComponent(g);
        Graphics2D dessin = (Graphics2D) g.create();
        for (int i = 0; i < calques.getSize(); i++) {
            Calque calque = calques.getElementAt(i);
            if (calque.estVisible() && calque.getOpacite() > 0) {
                dessin.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, calque.getOpacite() / 100f));
                dessin.drawImage(calque.getImage(), calque.getX(), calque.getY(), null);
            }
        }
        dessinerTraits(dessin);
        if (dernierPoint != null && apercu != null)
            dessin.draw(new Line2D.Double(dernierPoint, apercu));
        dessin.dispose();
    }

    private void dessinerTraits(Graphics2D dessin)
    {
        dessin.setComposite(AlphaComposite.SrcOver);
        dessin.setColor(Color.BLACK);
        dessin.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        dessin.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Line2D.Double segment : segments)
            dessin.draw(segment);
    }

    BufferedImage creerImageDessin()
    {
        if (!contientTraits())
            throw new IllegalArgumentException("Trace au moins un segment avant d’enregistrer.");

        // L’export utilise la toile entière et partage uniquement le rendu des traits.
        Dimension taille = getPreferredSize();
        BufferedImage image = new BufferedImage(taille.width, taille.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = image.createGraphics();
        dessinerTraits(dessin);
        dessin.dispose();
        return image;
    }

    private class GestionSouris extends MouseAdapter
    {
        @Override
        public void mousePressed(MouseEvent evenement)
        {
            requestFocusInWindow();
            if (modeDeplacement && calqueSelectionne != null && SwingUtilities.isLeftMouseButton(evenement)) {
                decalageSouris = new Point(evenement.getX() - calqueSelectionne.getX(),
                        evenement.getY() - calqueSelectionne.getY());
            }
        }

        @Override
        public void mouseReleased(MouseEvent evenement)
        {
            if (SwingUtilities.isLeftMouseButton(evenement))
                decalageSouris = null;
        }

        @Override
        public void mouseClicked(MouseEvent evenement)
        {
            if (SwingUtilities.isRightMouseButton(evenement))
                terminerTrace();
            else if (!modeDeplacement && SwingUtilities.isLeftMouseButton(evenement))
                tracer(evenement.getPoint());
        }

        @Override
        public void mouseMoved(MouseEvent evenement)
        {
            if (dernierPoint != null) {
                apercu = evenement.getPoint();
                repaint();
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
            if (decalageSouris != null) {
                int x = Math.max(0, evenement.getX() - decalageSouris.x);
                int y = Math.max(0, evenement.getY() - decalageSouris.y);
                calqueSelectionne.placer(x, y);
                afficherCalque(calqueSelectionne);
                scrollRectToVisible(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
            }
        }
    }
}
