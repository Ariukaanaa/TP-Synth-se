package vue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import controlleur.Controller;

public class Fenetre extends JFrame {
    private final Controller controleur = new Controller();
    private final JFileChooser selecteur = new JFileChooser();
    private final ZoneImage zoneImage = new ZoneImage(this::actualiserCommandes);
    private final JLabel nomFichier = new JLabel("Aucune image ouverte");
    private final DefaultListModel<ImageIcon> miniatures = new DefaultListModel<>();
    private final JList<ImageIcon> listeImages = new JList<>(miniatures);
    private final JButton decouper = new JButton("Découper");
    private final JButton enleverFond = new JButton("Enlever le fond");
    private final JButton enregistrer = new JButton("Enregistrer");
    private final JCheckBox redimensionner = new JCheckBox("Redimensionner");
    private final JTextField largeur = new JTextField(5);
    private final JTextField hauteur = new JTextField(5);

    public Fenetre() {
        super("Extraction d’images");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        selecteur.setFileFilter(new FileNameExtensionFilter("Images PNG ou JPEG", "png", "jpg", "jpeg"));
        selecteur.setAcceptAllFileFilterUsed(false);

        JMenuBar barre = new JMenuBar();
        JMenu fichier = new JMenu("Fichier");
        JMenuItem ouvrir = new JMenuItem("Ouvrir une image…");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        fichier.add(ouvrir);
        barre.add(fichier);
        setJMenuBar(barre);

        JSplitPane contenu = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT, creerZoneSource(), creerZoneResultats());
        contenu.setResizeWeight(0.7);
        contenu.setPreferredSize(new Dimension(1020, 620));
        setContentPane(contenu);
        pack();
        contenu.setDividerLocation(0.7);
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(null);
        actualiserCommandes();
    }

    private JPanel creerZoneSource() {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Image source"));

        JButton ouvrir = new JButton("Ouvrir une image");
        ouvrir.addActionListener(evenement -> ouvrirImage());
        decouper.addActionListener(evenement -> decouper());
        JPanel commandes = new JPanel(new FlowLayout(FlowLayout.LEFT));
        commandes.add(ouvrir);
        commandes.add(decouper);

        panneau.add(commandes, BorderLayout.NORTH);
        panneau.add(new JScrollPane(zoneImage), BorderLayout.CENTER);
        panneau.add(nomFichier, BorderLayout.SOUTH);
        return panneau;
    }

    private JPanel creerZoneResultats() {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Schémas extraits"));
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
        panneau.add(new JScrollPane(listeImages), BorderLayout.CENTER);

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
        panneau.add(commandes, BorderLayout.SOUTH);

        redimensionner.addActionListener(evenement -> {
            if (redimensionner.isSelected()) {
                actualiserCommandes();
            } else {
                afficherDimensions();
            }
        });
        enleverFond.addActionListener(evenement -> enleverFond());
        enregistrer.addActionListener(evenement -> enregistrer());
        return panneau;
    }

    private void ouvrirImage() {
        selecteur.setSelectedFile(null);
        selecteur.setCurrentDirectory(new File("images").getAbsoluteFile());
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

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

    private void decouper() {
        try {
            BufferedImage image = controleur.decouper(zoneImage.selection);
            miniatures.addElement(creerMiniature(image));
            int index = miniatures.size() - 1;
            listeImages.setSelectedIndex(index);
            listeImages.ensureIndexIsVisible(index);
        } catch (IllegalArgumentException e) {
            afficherErreur("Découpage impossible", e);
        }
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
        decouper.setEnabled(zoneImage.selection != null);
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

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Fenetre().setVisible(true));
    }

    static class ZoneImage extends JPanel {
        private BufferedImage image;
        private Point depart;
        private Rectangle selection;

        ZoneImage(Runnable selectionModifiee) {
            setAutoscrolls(true);
            MouseAdapter souris = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent evenement) {
                    if (SwingUtilities.isLeftMouseButton(evenement) && image != null
                            && evenement.getX() >= 0 && evenement.getX() < image.getWidth()
                            && evenement.getY() >= 0 && evenement.getY() < image.getHeight()) {
                        depart = evenement.getPoint();
                        selection = null;
                        selectionModifiee.run();
                        repaint();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent evenement) {
                    if (depart != null) {
                        actualiserSelection(evenement.getPoint());
                        scrollRectToVisible(new Rectangle(positionDansImage(evenement.getPoint()), new Dimension(1, 1)));
                    }
                }

                @Override
                public void mouseReleased(MouseEvent evenement) {
                    if (depart != null && SwingUtilities.isLeftMouseButton(evenement)) {
                        actualiserSelection(evenement.getPoint());
                        depart = null;
                        selectionModifiee.run();
                    }
                }
            };
            addMouseListener(souris);
            addMouseMotionListener(souris);
        }

        void afficher(BufferedImage image) {
            this.image = image;
            depart = null;
            selection = null;
            setPreferredSize(new Dimension(image.getWidth(), image.getHeight()));
            revalidate();
            scrollRectToVisible(new Rectangle(0, 0, 1, 1));
            repaint();
        }

        private Point positionDansImage(Point point) {
            return new Point(Math.max(0, Math.min(point.x, image.getWidth() - 1)),
                    Math.max(0, Math.min(point.y, image.getHeight() - 1)));
        }

        private void actualiserSelection(Point point) {
            // Les événements sont relatifs à l’image, même quand la vue est défilée.
            Point fin = positionDansImage(point);
            selection = depart.equals(fin) ? null
                    : new Rectangle(Math.min(depart.x, fin.x), Math.min(depart.y, fin.y),
                            Math.abs(depart.x - fin.x) + 1, Math.abs(depart.y - fin.y) + 1);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics dessin) {
            super.paintComponent(dessin);
            if (image != null) {
                dessin.drawImage(image, 0, 0, null);
            }
            if (selection != null) {
                dessin.setColor(new Color(40, 125, 230, 55));
                dessin.fillRect(selection.x, selection.y, selection.width, selection.height);
                dessin.setColor(new Color(25, 100, 215));
                dessin.drawRect(selection.x, selection.y, selection.width - 1, selection.height - 1);
            }
        }
    }
}
