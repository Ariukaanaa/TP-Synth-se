package vue;

import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;

/** Renderer Swing qui associe miniature et nom dans la liste d'images. */
class RenduImageDisponible extends DefaultListCellRenderer
{
    /** Conserve les couleurs standard de sélection tout en ajoutant l'icône. */
    @Override
    public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
            boolean selectionne, boolean focus)
    {
        // La liste est typée ImageDisponible; le renderer Swing reçoit toutefois Object.
        ImageDisponible entree = (ImageDisponible) valeur;
        JLabel etiquette = (JLabel) super.getListCellRendererComponent(
                liste, entree.nom, index, selectionne, focus);
        // Un espacement et une bordure aèrent chaque ligne du catalogue.
        etiquette.setIcon(entree.getMiniature());
        etiquette.setIconTextGap(10);
        etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        return etiquette;
    }
}