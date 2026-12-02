package vue;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/**
 * Vue qui gère les onglets de travail et l'onglet spécial « + ».
 * Chaque onglet créé possède un document métier indépendant.
 */
class OngletsCalques extends JTabbedPane
{
    private final JPanel ongletAjout = new JPanel();
    private int numeroCalque = 1;
    private boolean ajoutEnCours;

    OngletsCalques(PanneauCalque premier)
    {
        super(TOP, SCROLL_TAB_LAYOUT);
        ajouterOnglet(premier);
        addTab("+", ongletAjout);
        setToolTipTextAt(1, "Nouveau calque de travail");
        addChangeListener(evenement -> {
            if (getSelectedComponent() == ongletAjout && !ajoutEnCours) {
                ajoutEnCours = true;
                try {
                    PanneauCalque nouveau = premier.nouveauPanneau();
                    ajouterOnglet(nouveau);
                    setSelectedComponent(nouveau);
                } finally {
                    ajoutEnCours = false;
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement)
            {
                if (SwingUtilities.isLeftMouseButton(evenement) && evenement.getClickCount() == 2) {
                    int index = indexAtLocation(evenement.getX(), evenement.getY());
                    if (index >= 0 && getComponentAt(index) != ongletAjout)
                        renommerOnglet(index);
                }
            }
        });
    }

    private void ajouterOnglet(PanneauCalque panneau)
    {
        int position = indexOfComponent(ongletAjout);
        if (position < 0)
            position = getTabCount();
        insertTab("Calque " + numeroCalque++, null, panneau, "Double-clique pour renommer", position);
    }

    private void renommerOnglet(int index)
    {
        String nom = JOptionPane.showInputDialog(this, "Nom de l’onglet", getTitleAt(index));
        if (nom != null && !nom.isBlank())
            setTitleAt(index, nom.strip());
    }
}
