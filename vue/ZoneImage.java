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
    /** Image actuellement affichée; {@code null} tant qu'aucun fichier n'est ouvert. */
    private BufferedImage image;

    /** Premier point du glisser-déposer qui construit le rectangle de sélection. */
    private Point depart;

    /** Rectangle sélectionné dans les coordonnées réelles de l'image. */
    private Rectangle selection;

    /** Fonction rappelée pour que le panneau parent actualise ses boutons. */
    private final Runnable selectionModifiee;

    /**
     * Configure la zone et installe un même gestionnaire pour les clics et les
     * déplacements de souris.
     */
    ZoneImage(Runnable selectionModifiee)
    {
        this.selectionModifiee = selectionModifiee;
        // Autorise Swing à faire défiler automatiquement la zone pendant un glisser.
        setAutoscrolls(true);

        // MouseAdapter permet de ne redéfinir que les événements utiles.
        GestionSouris souris = new GestionSouris();
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    /**
     * Retourne une copie défensive de la sélection.
     * La vue appelante ne peut donc pas modifier notre rectangle interne.
     */
    Rectangle getSelection()
    {
        if (selection == null)
            return null;
        return new Rectangle(selection);
    }

    /** Regroupe tous les événements de sélection à la souris. */
    private class GestionSouris extends MouseAdapter 
    {
        @Override
        public void mousePressed(MouseEvent evenement)
        {
            // Une sélection commence uniquement avec le bouton gauche, sur l'image.
            if (SwingUtilities.isLeftMouseButton(evenement) && image != null
                    && evenement.getX() >= 0 && evenement.getX() < image.getWidth()
                    && evenement.getY() >= 0 && evenement.getY() < image.getHeight())
                {
                // Le point de départ reste fixe jusqu'au relâchement de la souris.
                depart = evenement.getPoint();

                // L'ancienne sélection disparaît dès qu'un nouveau geste commence.
                selection = null;

                // Le parent désactive immédiatement l'action de découpage.
                selectionModifiee.run();
                repaint();
            }
        }

        @Override
        public void mouseDragged(MouseEvent evenement)
        {
            if (depart != null)
            {
                // Recalcule l'aperçu du rectangle à chaque mouvement.
                actualiserSelection(evenement.getPoint());

                // Si la souris sort de la partie visible, le JScrollPane suit le geste.
                scrollRectToVisible(new Rectangle(positionDansImage(evenement.getPoint()), new Dimension(1, 1)));
            }
        }

        @Override
        public void mouseReleased(MouseEvent evenement)
        {
            if (depart != null && SwingUtilities.isLeftMouseButton(evenement))
            {
                // Un dernier calcul prend en compte la position exacte du relâchement.
                actualiserSelection(evenement.getPoint());

                // La valeur null indique qu'aucun geste de sélection n'est plus actif.
                depart = null;

                // Le panneau parent peut maintenant activer le bouton « Découper ».
                selectionModifiee.run();
            }
        }
    }

    /** Affiche une nouvelle image et remet la sélection à zéro. */
    void afficher(BufferedImage image)
    {
        this.image = image;
        depart = null;
        selection = null;
        // La taille préférée correspond aux pixels réels de l'image.
        setPreferredSize(new Dimension(image.getWidth(), image.getHeight()));

        // Informe le JScrollPane que les dimensions du composant ont changé.
        revalidate();

        // Replace la vue dans le coin supérieur gauche de la nouvelle image.
        scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        repaint();
    }

    /**
     * Limite un point aux bords de l'image. Cette contrainte empêche la création
     * d'une sélection qui dépasserait les pixels disponibles.
     */
    private Point positionDansImage(Point point)
    {
        return new Point(Math.max(0, Math.min(point.x, image.getWidth() - 1)),
                Math.max(0, Math.min(point.y, image.getHeight() - 1)));
    }

    /** Construit le rectangle normalisé entre le départ et le point courant. */
    private void actualiserSelection(Point point)
    {
        // Les événements sont relatifs à l’image, même quand la vue est défilée.
        Point fin = positionDansImage(point);
        // Un simple clic, sans largeur ni hauteur, ne constitue pas une sélection.
        selection = depart.equals(fin) ? null
                : new Rectangle(Math.min(depart.x, fin.x), Math.min(depart.y, fin.y),
                        // Le +1 inclut le pixel situé à chacune des deux extrémités.
                        Math.abs(depart.x - fin.x) + 1, Math.abs(depart.y - fin.y) + 1);
        repaint();
    }

    /** Dessine d'abord l'image, puis l'aperçu semi-transparent de la sélection. */
    @Override
    protected void paintComponent(Graphics dessin)
    {
        // Efface l'ancien contenu et peint le fond du JPanel.
        super.paintComponent(dessin);

        // L'image occupe son espace naturel, sans redimensionnement.
        if (image != null)
            dessin.drawImage(image, 0, 0, null);

        if (selection != null)
        {
            // Remplissage bleu translucide pour conserver l'image visible dessous.
            dessin.setColor(new Color(40, 125, 230, 55));
            dessin.fillRect(selection.x, selection.y, selection.width, selection.height);

            // Contour opaque d'un pixel qui délimite précisément la zone.
            dessin.setColor(new Color(25, 100, 215));
            dessin.drawRect(selection.x, selection.y, selection.width - 1, selection.height - 1);
        }
    }
}
