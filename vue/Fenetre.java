package vue;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;

import controlleur.Controller;

/** Fenêtre principale chargée uniquement d'assembler les vues Swing. */
public class Fenetre extends JFrame
{
    /** Assemble les panneaux autour du contrôleur injecté par le point d'entrée. */
    public Fenetre(Controller controleur)
    {
        // Le titre apparaît dans la barre supérieure de la fenêtre native.
        super("Extraction d’images");

        // Fermer la fenêtre principale arrête complètement l'application.
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Construction des trois vues principales autour d'un contrôleur commun.
        PanneauCalque panneauCalque = new PanneauCalque(controleur);
        PanneauResultats panneauResultats = new PanneauResultats(controleur, panneauCalque);
        PanneauSource panneauSource = new PanneauSource(controleur, panneauResultats);

        // Le menu « Fichier » est fourni par la vue qui sait ouvrir une source.
        JMenuBar barreMenus = panneauSource.creerBarreMenus();
        setJMenuBar(barreMenus);

        // L'écran de découpage place la source à gauche et les résultats à droite.
        JSplitPane contenu = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panneauSource, panneauResultats);

        // Lors d'un redimensionnement, 70 % de l'espace supplémentaire va à la source.
        contenu.setResizeWeight(0.7);

        // Le premier onglet sert à extraire les schémas, le second à les composer.
        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Découpage", contenu);
        onglets.addTab("Calque", new OngletsCalques(panneauCalque));
        // Le menu d'ouverture n'a de sens que dans l'onglet de découpage.
        onglets.addChangeListener(evenement -> barreMenus.getMenu(0).setEnabled(onglets.getSelectedIndex() == 0));

        // Taille initiale confortable avant le calcul final réalisé par pack().
        onglets.setPreferredSize(new Dimension(1020, 620));
        setContentPane(onglets);
        pack();

        // Positionne la séparation après que Swing connaît la taille finale.
        contenu.setDividerLocation(0.7);

        // Empêche la fenêtre de devenir inutilisable lorsqu'elle est réduite.
        setMinimumSize(new Dimension(640, 420));

        // Une valeur null centre la fenêtre sur l'écran principal.
        setLocationRelativeTo(null);
    }
}
