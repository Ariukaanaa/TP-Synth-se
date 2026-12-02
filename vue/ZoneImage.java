package vue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * Composant de rendu de l'image source.
 * Il ne modifie pas le métier et conserve seulement l'état visuel de la
 * sélection effectuée avec la souris.
 */
class ZoneImage extends JPanel
{
    private BufferedImage image;
    private Point depart;
    private Rectangle selection;
    private final Runnable selectionModifiee;

    ZoneImage(Runnable selectionModifiee)
    {
        this.selectionModifiee = selectionModifiee;
        setAutoscrolls(true);
        GestionSouris souris = new GestionSouris();
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    Rectangle getSelection()
    {
        if (selection == null)
            return null;
        return new Rectangle(selection);
    }

    // Le TP1 regroupe les événements dans une classe GestionSouris.
    private class GestionSouris extends MouseAdapter 
    {
        @Override
        public void mousePressed(MouseEvent evenement)
        {
            if (SwingUtilities.isLeftMouseButton(evenement) && image != null
                    && evenement.getX() >= 0 && evenement.getX() < image.getWidth()
                    && evenement.getY() >= 0 && evenement.getY() < image.getHeight())
                {
                depart = evenement.getPoint();
                selection = null;
                selectionModifiee.run();
                repaint();
            }
        }

        @Override
        public void mouseDragged(MouseEvent evenement)
        {
            if (depart != null)
            {
                actualiserSelection(evenement.getPoint());
                scrollRectToVisible(new Rectangle(positionDansImage(evenement.getPoint()), new Dimension(1, 1)));
            }
        }

        @Override
        public void mouseReleased(MouseEvent evenement)
        {
            if (depart != null && SwingUtilities.isLeftMouseButton(evenement))
            {
                actualiserSelection(evenement.getPoint());
                depart = null;
                selectionModifiee.run();
            }
        }
    }

    void afficher(BufferedImage image)
    {
        this.image = image;
        depart = null;
        selection = null;
        setPreferredSize(new Dimension(image.getWidth(), image.getHeight()));
        revalidate();
        scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        repaint();
    }

    private Point positionDansImage(Point point)
    {
        return new Point(Math.max(0, Math.min(point.x, image.getWidth() - 1)),
                Math.max(0, Math.min(point.y, image.getHeight() - 1)));
    }

    private void actualiserSelection(Point point)
    {
        // Les événements sont relatifs à l’image, même quand la vue est défilée.
        Point fin = positionDansImage(point);
        selection = depart.equals(fin) ? null
                : new Rectangle(Math.min(depart.x, fin.x), Math.min(depart.y, fin.y),
                        Math.abs(depart.x - fin.x) + 1, Math.abs(depart.y - fin.y) + 1);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics dessin)
    {
        super.paintComponent(dessin);
        if (image != null)
            dessin.drawImage(image, 0, 0, null);

        if (selection != null)
        {
            dessin.setColor(new Color(40, 125, 230, 55));
            dessin.fillRect(selection.x, selection.y, selection.width, selection.height);
            dessin.setColor(new Color(25, 100, 215));
            dessin.drawRect(selection.x, selection.y, selection.width - 1, selection.height - 1);
        }
    }
}
