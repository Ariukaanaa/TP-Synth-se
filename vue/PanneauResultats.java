package vue;

import java.awt.*;
import java.awt.image.*;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;

import controlleur.Controller;

/**
 * Vue des schémas extraits et des options d'export.
 * Les images sont demandées au contrôleur; Swing ne conserve que les miniatures.
 */
class PanneauResultats extends JPanel
{
    /** Contrôleur qui possède les images extraites en pleine résolution. */
    private final Controller controleur;

    /** Panneau auquel chaque schéma est aussi proposé comme image de calque. */
    private final PanneauCalque panneauCalque;

    /** Modèle Swing léger : il ne contient que les miniatures d'affichage. */
    private final DefaultListModel<ImageIcon> miniatures;

    /** Liste visuelle des schémas extraits. */
    private final JList<ImageIcon> listeImages;

    /** Bouton qui exporte le schéma actuellement sélectionné. */
    private final JButton enregistrer;

    /** Option qui autorise la saisie de dimensions de sortie différentes. */
    private final JCheckBox redimensionner;

    /** Largeur demandée lors d'un redimensionnement. */
    private final JTextField largeur;

    /** Hauteur demandée lors d'un redimensionnement. */
    private final JTextField hauteur;

    /** Construit la liste, les champs de dimensions et les commandes d'export. */
    PanneauResultats(Controller controleur, PanneauCalque panneauCalque)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.panneauCalque = panneauCalque;
        // Le modèle Swing est distinct du stockage métier conservé par le contrôleur.
        this.miniatures = new DefaultListModel<>();
        this.listeImages = new JList<>(miniatures);
        this.enregistrer = new JButton("Enregistrer");
        this.redimensionner = new JCheckBox("Redimensionner");
        this.largeur = new JTextField(5);
        this.hauteur = new JTextField(5);
        setBorder(BorderFactory.createTitledBorder("Schémas extraits"));

        // Une seule image peut être exportée à la fois.
        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Le renderer associe un nom numéroté à chaque vignette.
        listeImages.setCellRenderer(new RenduMiniature());
        listeImages.addListSelectionListener(this::selectionModifiee);
        add(new JScrollPane(listeImages), BorderLayout.CENTER);

        // Ce bloc contient l'option, les dimensions puis le bouton d'action.
        JPanel commandes = new JPanel(new BorderLayout());
        JPanel dimensions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        // setLabelFor améliore l'accessibilité et l'association label/champ.
        JLabel labelLargeur = new JLabel("Largeur (px)");
        labelLargeur.setLabelFor(largeur);
        JLabel labelHauteur = new JLabel("Hauteur (px)");
        labelHauteur.setLabelFor(hauteur);
        dimensions.add(labelLargeur);
        dimensions.add(largeur);
        dimensions.add(labelHauteur);
        dimensions.add(hauteur);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(enregistrer);
        commandes.add(redimensionner, BorderLayout.NORTH);
        commandes.add(dimensions, BorderLayout.CENTER);
        commandes.add(actions, BorderLayout.SOUTH);
        add(commandes, BorderLayout.SOUTH);

        // Les écouteurs ne font que router l'événement vers des méthodes nommées.
        redimensionner.addActionListener(this::redimensionnementModifie);
        enregistrer.addActionListener(this::actionEnregistrer);
        actualiserCommandes();
    }

    /** Réagit à une sélection stabilisée dans la liste. */
    private void selectionModifiee(ListSelectionEvent evenement)
    {
        // Pendant un glisser, Swing envoie plusieurs événements intermédiaires inutiles.
        if (!evenement.getValueIsAdjusting())
            afficherDimensions();
    }

    /** Active les champs ou restaure les dimensions réelles selon la case cochée. */
    private void redimensionnementModifie(ActionEvent evenement)
    {
        if (redimensionner.isSelected()) 
            actualiserCommandes();
        else
            afficherDimensions();
    }

    /** Adaptateur court utilisé comme ActionListener du bouton Enregistrer. */
    private void actionEnregistrer(ActionEvent evenement) { enregistrer(); }

    /** Personnalise chaque cellule de la liste avec son texte et sa miniature. */
    private class RenduMiniature extends DefaultListCellRenderer
    {
        @Override
        public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
                boolean selectionne, boolean focus)
        {
            // Le renderer standard gère déjà les couleurs de sélection et le focus.
            JLabel etiquette = (JLabel) super.getListCellRendererComponent(
                    liste, "Schéma " + (index + 1), index, selectionne, focus);
            // L'icône vient du DefaultListModel et le texte est calculé par l'indice.
            etiquette.setIcon((ImageIcon) valeur);
            etiquette.setIconTextGap(10);
            etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            return etiquette;
        }
    }

    /** Ajoute un nouveau résultat, le sélectionne et le partage avec les calques. */
    void ajouterSchema(BufferedImage image)
    {
        // Seule la miniature entre dans la liste; l'original reste dans le contrôleur.
        miniatures.addElement(creerMiniature(image));
        int index = miniatures.size() - 1;
        listeImages.setSelectedIndex(index);
        // Fait défiler automatiquement la liste jusqu'au nouvel élément.
        listeImages.ensureIndexIsVisible(index);

        // Rend le schéma disponible dans tous les espaces de composition.
        panneauCalque.ajouterImage("Schéma " + (index + 1), image);
    }

    /** Produit une miniature sans agrandir les petites images ni déformer le ratio. */
    static ImageIcon creerMiniature(BufferedImage image)
    {
        // Le plus petit rapport garantit le respect simultané des deux limites.
        double echelle = Math.min(1, Math.min(112.0 / image.getWidth(), 78.0 / image.getHeight()));
        int largeurMiniature = Math.max(1, (int) Math.round(image.getWidth() * echelle));
        int hauteurMiniature = Math.max(1, (int) Math.round(image.getHeight() * echelle));
        // SCALE_SMOOTH favorise la lisibilité de la vignette plutôt que la vitesse.
        return new ImageIcon(image.getScaledInstance(largeurMiniature, hauteurMiniature, Image.SCALE_SMOOTH));
    }

    /** Affiche les dimensions originales de l'image sélectionnée. */
    private void afficherDimensions()
    {
        int index = listeImages.getSelectedIndex();
        if (index >= 0) {
            // L'image complète est demandée au contrôleur à partir du même indice.
            BufferedImage image = controleur.imageExtraite(index);
            largeur.setText(Integer.toString(image.getWidth()));
            hauteur.setText(Integer.toString(image.getHeight()));
            // Une liste vide ou sans sélection doit laisser des champs vides.
        } else {
            largeur.setText("");
            hauteur.setText("");
        }
        actualiserCommandes();
    }

    /** Active ou désactive les contrôles selon la sélection et l'option choisie. */
    private void actualiserCommandes()
    {
        boolean schemaSelectionne = listeImages.getSelectedIndex() >= 0;
        enregistrer.setEnabled(schemaSelectionne);
        redimensionner.setEnabled(schemaSelectionne);
        // Les champs ne sont modifiables que si le redimensionnement est demandé.
        largeur.setEnabled(schemaSelectionne && redimensionner.isSelected());
        hauteur.setEnabled(schemaSelectionne && redimensionner.isSelected());
    }

    /** Demande un dossier puis confie la validation et l'export au contrôleur. */
    private void enregistrer()
    {
        JFileChooser destination = new JFileChooser();
        destination.setDialogTitle("Choisir un dossier de destination");
        // Ce dialogue choisit un dossier; le nom schemaNNN.png est automatique.
        destination.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (destination.showDialog(this, "Enregistrer ici") 
            != JFileChooser.APPROVE_OPTION )
            return;

        // Les textes ne sont transmis que lorsque l'option est active.
        boolean redimensionnerImage = redimensionner.isSelected();
        try {
            // Le contrôleur analyse les nombres et effectue le redimensionnement métier.
            Path fichier = controleur.enregistrer(listeImages.getSelectedIndex(),
                    destination.getSelectedFile().toPath(),
                    redimensionnerImage ? largeur.getText() : null,
                    redimensionnerImage ? hauteur.getText() : null);
            JOptionPane.showMessageDialog(this, "Image enregistrée dans " + fichier.toAbsolutePath());
        } catch (IOException | IllegalArgumentException e) {
            afficherErreur("Enregistrement impossible", e);
        }
    }

    /** Affiche une erreur modale avec un titre adapté à l'opération. */
    private void afficherErreur(String titre, Exception erreur)
    {
        JOptionPane.showMessageDialog(this, erreur.getMessage(), titre, JOptionPane.ERROR_MESSAGE);
    }
}
