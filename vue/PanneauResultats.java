package vue;

import java.awt.*;
import java.awt.image.*;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;

import controlleur.Controller;

class PanneauResultats extends JPanel
{
    private final Controller controleur;
    private final PanneauCalque panneauCalque;
    private final DefaultListModel<ImageIcon> miniatures;
    private final JList<ImageIcon> listeImages;
    private final JButton enleverFond;
    private final JButton enregistrer;
    private final JCheckBox redimensionner;
    private final JTextField largeur;
    private final JTextField hauteur;

    PanneauResultats(Controller controleur, PanneauCalque panneauCalque)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.panneauCalque = panneauCalque;
        this.miniatures = new DefaultListModel<>();
        this.listeImages = new JList<>(miniatures);
        this.enleverFond = new JButton("Enlever le fond");
        this.enregistrer = new JButton("Enregistrer");
        this.redimensionner = new JCheckBox("Redimensionner");
        this.largeur = new JTextField(5);
        this.hauteur = new JTextField(5);
        setBorder(BorderFactory.createTitledBorder("Schémas extraits"));

        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeImages.setCellRenderer(new RenduMiniature());
        listeImages.addListSelectionListener(this::selectionModifiee);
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

        redimensionner.addActionListener(this::redimensionnementModifie);
        enleverFond.addActionListener(this::actionEnleverFond);
        enregistrer.addActionListener(this::actionEnregistrer);
        actualiserCommandes();
    }

    private void selectionModifiee(ListSelectionEvent evenement)
    {
        if (!evenement.getValueIsAdjusting())
            afficherDimensions();
    }

    private void redimensionnementModifie(ActionEvent evenement)
    {
        if (redimensionner.isSelected()) 
            actualiserCommandes();
        else
            afficherDimensions();
    }

    private void actionEnleverFond(ActionEvent evenement) { enleverFond(); }

    private void actionEnregistrer(ActionEvent evenement) { enregistrer(); }

    private class RenduMiniature extends DefaultListCellRenderer
    {
        @Override
        public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
                boolean selectionne, boolean focus)
        {
            JLabel etiquette = (JLabel) super.getListCellRendererComponent(
                    liste, "Schéma " + (index + 1), index, selectionne, focus);
            etiquette.setIcon((ImageIcon) valeur);
            etiquette.setIconTextGap(10);
            etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            return etiquette;
        }
    }

    void ajouterSchema(BufferedImage image)
    {
        miniatures.addElement(creerMiniature(image));
        int index = miniatures.size() - 1;
        listeImages.setSelectedIndex(index);
        listeImages.ensureIndexIsVisible(index);
        panneauCalque.ajouterImage("Schéma " + (index + 1), image);
    }

    static ImageIcon creerMiniature(BufferedImage image)
    {
        double echelle = Math.min(1, Math.min(112.0 / image.getWidth(), 78.0 / image.getHeight()));
        int largeurMiniature = Math.max(1, (int) Math.round(image.getWidth() * echelle));
        int hauteurMiniature = Math.max(1, (int) Math.round(image.getHeight() * echelle));
        return new ImageIcon(image.getScaledInstance(largeurMiniature, hauteurMiniature, Image.SCALE_SMOOTH));
    }

    private void enleverFond()
    {
        int index = listeImages.getSelectedIndex();
        BufferedImage image = controleur.enleverFond(index);
        miniatures.set(index, creerMiniature(image));
        panneauCalque.actualiserImage(image);
    }

    private void afficherDimensions()
    {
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

    private void actualiserCommandes()
    {
        boolean schemaSelectionne = listeImages.getSelectedIndex() >= 0;
        enleverFond.setEnabled(schemaSelectionne);
        enregistrer.setEnabled(schemaSelectionne);
        redimensionner.setEnabled(schemaSelectionne);
        largeur.setEnabled(schemaSelectionne && redimensionner.isSelected());
        hauteur.setEnabled(schemaSelectionne && redimensionner.isSelected());
    }

    private void enregistrer()
    {
        JFileChooser destination = new JFileChooser();
        destination.setDialogTitle("Choisir un dossier de destination");
        destination.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (destination.showDialog(this, "Enregistrer ici") 
            != JFileChooser.APPROVE_OPTION )
            return;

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

    private void afficherErreur(String titre, Exception erreur)
    {
        JOptionPane.showMessageDialog(this, erreur.getMessage(), titre, JOptionPane.ERROR_MESSAGE);
    }
}
