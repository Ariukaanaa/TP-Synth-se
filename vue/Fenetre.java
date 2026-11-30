package vue;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JSplitPane;

import controlleur.Controller;

public class Fenetre extends JFrame {
    public Fenetre() {
        super("Extraction d’images");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Controller controleur = new Controller();
        PanneauResultats panneauResultats = new PanneauResultats(controleur);
        PanneauSource panneauSource = new PanneauSource(controleur, panneauResultats::ajouterSchema);

        setJMenuBar(panneauSource.creerBarreMenus());

        JSplitPane contenu = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT, panneauSource, panneauResultats);
        contenu.setResizeWeight(0.7);
        contenu.setPreferredSize(new Dimension(1020, 620));
        setContentPane(contenu);
        pack();
        contenu.setDividerLocation(0.7);
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(null);
    }
}
