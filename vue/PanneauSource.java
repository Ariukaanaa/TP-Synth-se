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
    /** Façade MVC utilisée pour ouvrir et découper les images. */
    private final Controller controleur;

    /** Vue destinataire des schémas produits par le découpage. */
    private final PanneauResultats panneauResultats;

    /** Sélecteur réutilisé à chaque ouverture de fichier. */
    private final JFileChooser selecteur = new JFileChooser();

    /** Zone centrale qui affiche l'image et recueille le rectangle de sélection. */
    private final ZoneImage zoneImage = new ZoneImage(this::actualiserCommandes);

    /** Nom visible et chemin complet en info-bulle de la source actuelle. */
    private final JLabel nomFichier = new JLabel("Aucune image ouverte");

    /** Action principale, activée seulement lorsqu'une sélection existe. */
    private final JButton decouper = new JButton("Découper");

    /** Construit le panneau et connecte chaque composant à son action. */
    PanneauSource(Controller controleur, PanneauResultats panneauResultats)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.panneauResultats = panneauResultats;
        // Le titre rend la fonction du panneau visible dans la fenêtre principale.
        setBorder(BorderFactory.createTitledBorder("Image source"));

        // Restreint le dialogue aux formats que le métier sait décoder.
        selecteur.setFileFilter(new FileNameExtensionFilter("Images PNG ou JPEG", "png", "jpg", "jpeg"));
        selecteur.setAcceptAllFileFilterUsed(false);

        // Les boutons ne contiennent aucune logique métier : ils appellent des méthodes de vue.
        JButton ouvrir = new JButton("Ouvrir une image");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        decouper.addActionListener(evenement -> decouper());
        // Barre de commandes horizontale affichée au-dessus de l'image.
        JPanel commandes = new JPanel(new FlowLayout(FlowLayout.LEFT));
        commandes.add(ouvrir);
        commandes.add(decouper);

        // BorderLayout réserve le centre extensible à la zone défilable.
        add(commandes, BorderLayout.NORTH);
        add(new JScrollPane(zoneImage), BorderLayout.CENTER);
        add(nomFichier, BorderLayout.SOUTH);
        // Initialise correctement l'état désactivé du bouton Découper.
        actualiserCommandes();
    }

    /** Crée le menu Fichier en réutilisant exactement la même action d'ouverture. */
    JMenuBar creerBarreMenus()
    {
        JMenuBar barre = new JMenuBar();
        JMenu fichier = new JMenu("Fichier");
        // Le caractère « … » indique qu'un dialogue sera ouvert.
        JMenuItem ouvrir = new JMenuItem("Ouvrir une image…");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        fichier.add(ouvrir);
        barre.add(fichier);
        return barre;
    }

    /** Demande un fichier au visiteur puis confie sa lecture au contrôleur. */
    private void ouvrirImage()
    {
        // Efface un ancien choix afin que le dialogue ne présélectionne rien.
        selecteur.setSelectedFile(null);

        // Le dossier d'exemples est proposé par défaut, sans être obligatoire.
        selecteur.setCurrentDirectory(new File("images").getAbsoluteFile());

        // Fermer ou annuler le dialogue ne modifie pas l'image actuelle.
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        File fichier = selecteur.getSelectedFile();
        try {
            // Le contrôleur valide et décode le fichier; la vue ne fait que l'afficher.
            zoneImage.afficher(controleur.ouvrirImage(fichier));

            // Le libellé reste court, tandis que l'info-bulle fournit le chemin complet.
            nomFichier.setText(fichier.getName());
            nomFichier.setToolTipText(fichier.getAbsolutePath());
            actualiserCommandes();
        // Les erreurs d'entrée-sortie sont transformées en message compréhensible.
        } catch (IOException e) {
            afficherErreur("Ouverture impossible", e);
        }
    }

    /** Envoie le rectangle au contrôleur et transfère l'image obtenue aux résultats. */ 
    private void decouper()
    {
        try {
            // L'image renvoyée reste aussi conservée dans le contrôleur.
            BufferedImage image = controleur.decouper(zoneImage.getSelection());
            panneauResultats.ajouterSchema(image);
        } catch (IllegalArgumentException e) {
            afficherErreur("Découpage impossible", e);
        }
    }

    /** Synchronise l'état du bouton avec l'existence d'une sélection valide. */
    private void actualiserCommandes()
    {
        decouper.setEnabled(zoneImage.getSelection() != null);
    }

    /** Centralise l'affichage homogène des erreurs de ce panneau. */
    private void afficherErreur(String titre, Exception erreur)
    {
        JOptionPane.showMessageDialog(this, erreur.getMessage(), titre, JOptionPane.ERROR_MESSAGE);
    }
}
