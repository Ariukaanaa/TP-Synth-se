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
    /** Faux onglet placé à la fin et utilisé comme bouton d'ajout. */
    private final JPanel ongletAjout = new JPanel();

    /** Numéro attribué au prochain onglet créé automatiquement. */
    private int numeroCalque = 1;

    /** Verrou qui évite deux créations pendant les événements de changement. */
    private boolean ajoutEnCours;

    /** Initialise la liste avec le premier espace de travail et l'onglet « + ». */
    OngletsCalques(PanneauCalque premier)
    {
        // Les onglets restent sur une ligne et deviennent défilables s'ils sont nombreux.
        super(TOP, SCROLL_TAB_LAYOUT);
        ajouterOnglet(premier);

        // Ce composant vide sert seulement de cible cliquable pour créer un onglet.
        addTab("+", ongletAjout);
        setToolTipTextAt(1, "Nouveau calque de travail");
        addChangeListener(evenement -> {
            // Sélectionner « + » crée immédiatement un véritable panneau.
            if (getSelectedComponent() == ongletAjout && !ajoutEnCours) {
                ajoutEnCours = true;
                try {
                    // Les images disponibles sont partagées, mais le document est nouveau.
                    PanneauCalque nouveau = premier.nouveauPanneau();
                    ajouterOnglet(nouveau);
                    setSelectedComponent(nouveau);
                } finally {
                    // Le verrou doit toujours être libéré, même en cas d'erreur.
                    ajoutEnCours = false;
                }
            }
        });
        // Un double-clic sur le titre permet de donner un nom parlant à l'onglet.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement)
            {
                if (SwingUtilities.isLeftMouseButton(evenement) && evenement.getClickCount() == 2) {
                    // indexAtLocation traduit les coordonnées du clic en indice d'onglet.
                    int index = indexAtLocation(evenement.getX(), evenement.getY());

                    // L'onglet « + » ne doit jamais pouvoir être renommé.
                    if (index >= 0 && getComponentAt(index) != ongletAjout)
                        renommerOnglet(index);
                }
            }
        });
    }

    /** Insère toujours un document juste avant l'onglet spécial « + ». */
    private void ajouterOnglet(PanneauCalque panneau)
    {
        int position = indexOfComponent(ongletAjout);
        // Pendant l'initialisation, l'onglet d'ajout n'existe pas encore.
        if (position < 0)
            position = getTabCount();
        insertTab("Calque " + numeroCalque++, null, panneau, "Double-clique pour renommer", position);
    }

    /** Demande un nouveau titre et ignore les annulations ou textes vides. */
    private void renommerOnglet(int index)
    {
        String nom = JOptionPane.showInputDialog(this, "Nom de l’onglet", getTitleAt(index));
        if (nom != null && !nom.isBlank())
            setTitleAt(index, nom.strip());
    }
}
