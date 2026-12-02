package vue;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.filechooser.FileNameExtensionFilter;

import controlleur.Controller;

/**
 * Vue de l'image source et de la sélection rectangulaire à découper.
 * Les opérations de fichier et d'extraction sont déléguées au contrôleur.
 */
class PanneauSource extends JPanel
{
    private final Controller controleur;
    private final PanneauResultats panneauResultats;
    private final JFileChooser selecteur = new JFileChooser();
    private final ZoneImage zoneImage = new ZoneImage(this::actualiserCommandes);
    private final JLabel nomFichier = new JLabel("Aucune image ouverte");
    private final JButton decouper = new JButton("Découper");

    PanneauSource(Controller controleur, PanneauResultats panneauResultats)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.panneauResultats = panneauResultats;
        setBorder(BorderFactory.createTitledBorder("Image source"));

        selecteur.setFileFilter(new FileNameExtensionFilter("Images PNG ou JPEG", "png", "jpg", "jpeg"));
        selecteur.setAcceptAllFileFilterUsed(false);

        JButton ouvrir = new JButton("Ouvrir une image");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        decouper.addActionListener(evenement -> decouper());
        JPanel commandes = new JPanel(new FlowLayout(FlowLayout.LEFT));
        commandes.add(ouvrir);
        commandes.add(decouper);

        add(commandes, BorderLayout.NORTH);
        add(new JScrollPane(zoneImage), BorderLayout.CENTER);
        add(nomFichier, BorderLayout.SOUTH);
        actualiserCommandes();
    }

    JMenuBar creerBarreMenus()
    {
        JMenuBar barre = new JMenuBar();
        JMenu fichier = new JMenu("Fichier");
        JMenuItem ouvrir = new JMenuItem("Ouvrir une image…");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        fichier.add(ouvrir);
        barre.add(fichier);
        return barre;
    }

    private void ouvrirImage()
    {
        selecteur.setSelectedFile(null);
        selecteur.setCurrentDirectory(new File("images").getAbsoluteFile());
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        File fichier = selecteur.getSelectedFile();
        try {
            zoneImage.afficher(controleur.ouvrirImage(fichier));
            nomFichier.setText(fichier.getName());
            nomFichier.setToolTipText(fichier.getAbsolutePath());
            actualiserCommandes();
        } catch (IOException e) {
            afficherErreur("Ouverture impossible", e);
        }
    }

    private void decouper()
    {
        try {
            BufferedImage image = controleur.decouper(zoneImage.getSelection());
            panneauResultats.ajouterSchema(image);
        } catch (IllegalArgumentException e) {
            afficherErreur("Découpage impossible", e);
        }
    }

    private void actualiserCommandes()
    {
        decouper.setEnabled(zoneImage.getSelection() != null);
    }

    private void afficherErreur(String titre, Exception erreur)
    {
        JOptionPane.showMessageDialog(this, erreur.getMessage(), titre, JOptionPane.ERROR_MESSAGE);
    }
}
