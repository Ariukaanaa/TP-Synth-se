package vue;

import java.awt.Rectangle;
import java.awt.event.MouseEvent;

import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.SwingUtilities;

import metier.Calque;

/** JList permettant de désélectionner dans la zone vide sous les cellules. */
class ListeCalques extends JList<Calque>
{
    /** Réutilise directement le modèle de liste fourni par le panneau. */
    ListeCalques(DefaultListModel<Calque> calques) { super(calques); }

    /** Intercepte le clic avant que le comportement standard de JList ne s'exécute. */
    @Override
    protected void processMouseEvent(MouseEvent evenement)
    {
        // Seul le début d'un clic gauche doit pouvoir vider la sélection.
        if (evenement.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(evenement)) {
            int index = locationToIndex(evenement.getPoint());
            Rectangle cellule = index < 0 ? null : getCellBounds(index, index);
            // Swing renvoie la cellule la plus proche, y compris sous le dernier calque.
            if (cellule == null || !cellule.contains(evenement.getPoint())) {
                clearSelection();
                requestFocusInWindow();
                // consume empêche JList de resélectionner la cellule la plus proche.
                evenement.consume();
                return;
            }
        }
        // Tous les vrais clics de cellule gardent le comportement Swing habituel.
        super.processMouseEvent(evenement);
    }
}