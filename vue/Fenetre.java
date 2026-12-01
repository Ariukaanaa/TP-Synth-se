package vue;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;

import controlleur.Controller;

public class Fenetre extends JFrame
{
    public Fenetre()
    {
        super("Extraction d’images");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Controller controleur = new Controller();
        PanneauCalque panneauCalque = new PanneauCalque();
        PanneauResultats panneauResultats = new PanneauResultats(controleur, panneauCalque);
        PanneauSource panneauSource = new PanneauSource(controleur, panneauResultats);

        JMenuBar barreMenus = panneauSource.creerBarreMenus();
        setJMenuBar(barreMenus);

        JSplitPane contenu = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panneauSource, panneauResultats);
        contenu.setResizeWeight(0.7);
        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Découpage", contenu);
        onglets.addTab("Calque", new OngletsCalques(panneauCalque));
        onglets.addChangeListener(evenement -> barreMenus.getMenu(0).setEnabled(onglets.getSelectedIndex() == 0));
        onglets.setPreferredSize(new Dimension(1020, 620));
        setContentPane(onglets);
        pack();
        contenu.setDividerLocation(0.7);
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(null);
    }
}
