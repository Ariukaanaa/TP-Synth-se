package vue;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;

public class Fenetre extends JFrame {
    private final JFileChooser selecteur = new JFileChooser();
    private final JLabel nomFichier = new JLabel("Aucun fichier sélectionné");
    private final DefaultListModel<Path> imagesCreees = new DefaultListModel<>();
    private final JLabel listeVide = new JLabel("Aucune image créée pour le moment.");
    private File fichierSelectionne;

    public Fenetre() {
        super("Extraction d’images");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JSplitPane contenu = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT, creerZoneSelection(), creerZoneImages());
        contenu.setResizeWeight(0.5);
        contenu.setPreferredSize(new Dimension(840, 480));
        setContentPane(contenu);
        pack();
        contenu.setDividerLocation(0.5);
        setLocationRelativeTo(null);
    }

    private JPanel creerZoneSelection() {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Fichier source"));

        JButton choisir = new JButton("Choisir un fichier…");
        choisir.addActionListener(evenement -> choisirFichier());

        JPanel commandes = new JPanel(new FlowLayout(FlowLayout.LEFT));
        commandes.add(choisir);
        panneau.add(commandes, BorderLayout.NORTH);
        nomFichier.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        nomFichier.setVerticalAlignment(JLabel.TOP);
        panneau.add(nomFichier, BorderLayout.CENTER);
        return panneau;
    }

    private JPanel creerZoneImages() {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Images créées"));
        listeVide.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panneau.add(listeVide, BorderLayout.NORTH);
        panneau.add(new JScrollPane(new JList<>(imagesCreees)), BorderLayout.CENTER);
        return panneau;
    }

    private void choisirFichier() {
        if (selecteur.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            fichierSelectionne = selecteur.getSelectedFile();
            nomFichier.setText(fichierSelectionne.getName());
            nomFichier.setToolTipText(fichierSelectionne.getAbsolutePath());
        }
    }

    public File getFichierSelectionne() {
        return fichierSelectionne;
    }

    public void ajouterImageCreee(Path image) {
        Runnable ajouter = () -> {
            imagesCreees.add(0, image);
            listeVide.setVisible(false);
        };

        if (SwingUtilities.isEventDispatchThread()) {
            ajouter.run();
        } else {
            SwingUtilities.invokeLater(ajouter);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Fenetre().setVisible(true));
    }
}
