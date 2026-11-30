package vue;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import controlleur.Controller;

class PanneauResultats extends JPanel {
    private final Controller controleur;
    private final DefaultListModel<ImageIcon> miniatures = new DefaultListModel<>();
    private final JList<ImageIcon> listeImages = new JList<>(miniatures);
    private final JButton enleverFond = new JButton("Enlever le fond");
    private final JButton enregistrer = new JButton("Enregistrer");
    private final JCheckBox redimensionner = new JCheckBox("Redimensionner");
    private final JTextField largeur = new JTextField(5);
    private final JTextField hauteur = new JTextField(5);

    PanneauResultats(Controller controleur) {
        super(new BorderLayout());
        this.controleur = controleur;
        setBorder(BorderFactory.createTitledBorder("Schémas extraits"));

        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        DefaultListCellRenderer rendu = new DefaultListCellRenderer();
        listeImages.setCellRenderer((liste, miniature, index, selectionne, focus) -> {
            JLabel etiquette = (JLabel) rendu.getListCellRendererComponent(
                    liste, "Schéma " + (index + 1), index, selectionne, focus);
            etiquette.setIcon(miniature);
            etiquette.setIconTextGap(10);
            etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            return etiquette;
        });
        listeImages.addListSelectionListener(evenement -> {
            if (!evenement.getValueIsAdjusting()) {
                afficherDimensions();
            }
        });
        add(new JScrollPane(listeImages), BorderLayout.CENTER);

        JPanel commandes = new JPanel(new BorderLayout());
        JPanel dimensions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel labelLargeur = new JLabel("Largeur (px)");
        labelLargeur.setLabelFor(largeur);
        JLabel labelHauteur = new JLabel("Hauteur (px)");
        labelHauteur.setLabelFor(hauteur);
        dimensions.add(labelLargeur);
        dimensions.add(largeur);
        dimensions.add(labelHauteur);
        dimensions.add(hauteur);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(enleverFond);
        actions.add(enregistrer);
        commandes.add(redimensionner, BorderLayout.NORTH);
        commandes.add(dimensions, BorderLayout.CENTER);
        commandes.add(actions, BorderLayout.SOUTH);
        add(commandes, BorderLayout.SOUTH);

        redimensionner.addActionListener(evenement -> {
            if (redimensionner.isSelected()) {
                actualiserCommandes();
            } else {
                afficherDimensions();
            }
        });
        enleverFond.addActionListener(evenement -> enleverFond());
        enregistrer.addActionListener(evenement -> enregistrer());
        actualiserCommandes();
    }

    void ajouterSchema(BufferedImage image) {
        miniatures.addElement(creerMiniature(image));
        int index = miniatures.size() - 1;
        listeImages.setSelectedIndex(index);
        listeImages.ensureIndexIsVisible(index);
    }

    private ImageIcon creerMiniature(BufferedImage image) {
        double echelle = Math.min(1, Math.min(112.0 / image.getWidth(), 78.0 / image.getHeight()));
        int largeurMiniature = Math.max(1, (int) Math.round(image.getWidth() * echelle));
        int hauteurMiniature = Math.max(1, (int) Math.round(image.getHeight() * echelle));
        return new ImageIcon(image.getScaledInstance(largeurMiniature, hauteurMiniature, Image.SCALE_SMOOTH));
    }

    private void enleverFond() {
        int index = listeImages.getSelectedIndex();
        miniatures.set(index, creerMiniature(controleur.enleverFond(index)));
    }

    private void afficherDimensions() {
        int index = listeImages.getSelectedIndex();
        if (index >= 0) {
            BufferedImage image = controleur.imageExtraite(index);
            largeur.setText(Integer.toString(image.getWidth()));
            hauteur.setText(Integer.toString(image.getHeight()));
        } else {
            largeur.setText("");
            hauteur.setText("");
        }
        actualiserCommandes();
    }

    private void actualiserCommandes() {
        boolean schemaSelectionne = listeImages.getSelectedIndex() >= 0;
        enleverFond.setEnabled(schemaSelectionne);
        enregistrer.setEnabled(schemaSelectionne);
        redimensionner.setEnabled(schemaSelectionne);
        largeur.setEnabled(schemaSelectionne && redimensionner.isSelected());
        hauteur.setEnabled(schemaSelectionne && redimensionner.isSelected());
    }

    private void enregistrer() {
        JFileChooser destination = new JFileChooser();
        destination.setDialogTitle("Choisir un dossier de destination");
        destination.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (destination.showDialog(this, "Enregistrer ici") != JFileChooser.APPROVE_OPTION) {
            return;
        }

        boolean redimensionnerImage = redimensionner.isSelected();
        try {
            Path fichier = controleur.enregistrer(listeImages.getSelectedIndex(),
                    destination.getSelectedFile().toPath(),
                    redimensionnerImage ? largeur.getText() : null,
                    redimensionnerImage ? hauteur.getText() : null);
            JOptionPane.showMessageDialog(this, "Image enregistrée dans " + fichier.toAbsolutePath());
        } catch (IOException | IllegalArgumentException e) {
            afficherErreur("Enregistrement impossible", e);
        }
    }

    private void afficherErreur(String titre, Exception erreur) {
        JOptionPane.showMessageDialog(this, erreur.getMessage(), titre, JOptionPane.ERROR_MESSAGE);
    }
}