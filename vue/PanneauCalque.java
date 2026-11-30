package vue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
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
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;

import metier.Calque;
import metier.Extraction;

class PanneauCalque extends JPanel
{
    private final DefaultListModel<ImageDisponible> images = new DefaultListModel<>();
    private final JList<ImageDisponible> listeImages = new JList<>(images);
    private final DefaultListModel<Calque> calques = new DefaultListModel<>();
    private final JList<Calque> listeCalques = new JList<>(calques);
    private final JButton ajouterCalque = new JButton("Ajouter au calque");
    private final JButton retirer = new JButton("Retirer");
    private final JButton monter = new JButton("Monter");
    private final JButton descendre = new JButton("Descendre");
    private final JButton annuler = new JButton("Annuler le dernier trait");
    private final JButton effacer = new JButton("Effacer les traits");
    private final JButton enregistrer = new JButton("Enregistrer le dessin");
    private final JCheckBox visible = new JCheckBox("Visible");
    private final JSlider opacite = new JSlider(0, 100, 50);
    private final JLabel valeurOpacite = new JLabel("Opacité");
    private final ZoneDessin zoneDessin = new ZoneDessin(calques, this::actualiserBoutonsDessin);
    private boolean miseAJourControles;

    PanneauCalque()
    {
        super(new BorderLayout());

        JPanel toile = new JPanel(new BorderLayout());
        toile.setBorder(BorderFactory.createTitledBorder("Zone de dessin"));
        toile.add(creerModes(), BorderLayout.NORTH);
        toile.add(new JScrollPane(zoneDessin), BorderLayout.CENTER);

        JPanel commandesDessin = new JPanel(new GridLayout(0, 1, 0, 4));
        commandesDessin.add(annuler);
        commandesDessin.add(effacer);
        commandesDessin.add(enregistrer);
        JPanel colonne = new JPanel(new BorderLayout(0, 6));
        JPanel listes = new JPanel(new GridLayout(2, 1, 0, 6));
        listes.add(creerPanneauImages());
        listes.add(creerPanneauCalques());
        colonne.add(listes, BorderLayout.CENTER);
        colonne.add(commandesDessin, BorderLayout.SOUTH);
        colonne.setPreferredSize(new Dimension(300, 600));
        colonne.setMinimumSize(new Dimension(280, 320));

        JSplitPane contenu = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, toile, colonne);
        contenu.setResizeWeight(1);
        add(contenu, BorderLayout.CENTER);

        annuler.addActionListener(evenement -> zoneDessin.annulerTrait());
        effacer.addActionListener(evenement -> effacerTraits());
        enregistrer.addActionListener(evenement -> enregistrerDessin());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "terminerTrace");
        getActionMap().put("terminerTrace", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { zoneDessin.terminerTrace(); }
        });

        actualiserCalqueSelectionne();
        actualiserBoutonsDessin();
    }

    private JPanel creerModes()
    {
        JRadioButton dessin = new JRadioButton("Mode Dessin", true);
        JRadioButton deplacement = new JRadioButton("Mode Déplacement");
        ButtonGroup modes = new ButtonGroup();
        modes.add(dessin);
        modes.add(deplacement);
        dessin.addActionListener(evenement -> zoneDessin.setModeDeplacement(false));
        deplacement.addActionListener(evenement -> zoneDessin.setModeDeplacement(true));

        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panneau.add(dessin);
        panneau.add(deplacement);
        return panneau;
    }

    private JPanel creerPanneauImages()
    {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Images disponibles"));
        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeImages.setCellRenderer(new RenduImageDisponible());
        listeImages.addListSelectionListener(evenement -> ajouterCalque.setEnabled(!listeImages.isSelectionEmpty()));
        panneau.add(new JScrollPane(listeImages), BorderLayout.CENTER);

        JButton importer = new JButton("Ajouter une image");
        importer.addActionListener(evenement -> importerImages());
        ajouterCalque.setEnabled(false);
        ajouterCalque.addActionListener(evenement -> ajouterImageAuCalque());
        JPanel commandes = new JPanel(new GridLayout(1, 2, 4, 0));
        commandes.add(importer);
        commandes.add(ajouterCalque);
        panneau.add(commandes, BorderLayout.SOUTH);
        return panneau;
    }

    private JPanel creerPanneauCalques()
    {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Calques actifs"));
        listeCalques.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeCalques.addListSelectionListener(evenement -> {
            if (!evenement.getValueIsAdjusting())
                actualiserCalqueSelectionne();
        });
        panneau.add(new JScrollPane(listeCalques), BorderLayout.CENTER);

        JPanel commandes = new JPanel(new GridLayout(0, 1));
        JPanel transparence = new JPanel(new BorderLayout());
        valeurOpacite.setLabelFor(opacite);
        transparence.add(valeurOpacite, BorderLayout.WEST);
        transparence.add(opacite, BorderLayout.CENTER);
        transparence.add(visible, BorderLayout.EAST);
        commandes.add(transparence);
        JPanel ordre = new JPanel(new GridLayout(1, 3, 4, 0));
        ordre.add(descendre);
        ordre.add(monter);
        ordre.add(retirer);
        commandes.add(ordre);
        panneau.add(commandes, BorderLayout.SOUTH);

        opacite.addChangeListener(evenement -> modifierOpacite());
        visible.addActionListener(evenement -> modifierVisibilite());
        monter.addActionListener(evenement -> changerOrdre(1));
        descendre.addActionListener(evenement -> changerOrdre(-1));
        retirer.addActionListener(evenement -> retirerCalque());
        return panneau;
    }

    void ajouterImage(String nom, BufferedImage image)
    {
        images.addElement(new ImageDisponible(nom, image));
    }

    void actualiserImage(BufferedImage image)
    {
        for (int i = 0; i < images.size(); i++) {
            ImageDisponible entree = images.get(i);
            if (entree.image == image)
                images.set(i, new ImageDisponible(entree.nom, image));
        }
        zoneDessin.repaint();
    }

    private void importerImages()
    {
        JFileChooser selecteur = new JFileChooser(new File("images"));
        selecteur.setMultiSelectionEnabled(true);
        selecteur.setAcceptAllFileFilterUsed(false);
        selecteur.setFileFilter(new FileNameExtensionFilter("Images PNG ou JPEG", "png", "jpg", "jpeg"));
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        for (File fichier : selecteur.getSelectedFiles()) {
            try {
                ajouterImage(fichier.getName(), Extraction.lireImage(fichier));
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, fichier.getName() + " · " + e.getMessage(),
                        "Ouverture impossible", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void ajouterImageAuCalque()
    {
        ImageDisponible entree = listeImages.getSelectedValue();
        if (entree == null)
            return;

        Calque calque = new Calque(entree.nom, entree.image);
        calques.addElement(calque);
        int dernier = calques.size() - 1;
        listeCalques.setSelectedIndex(dernier);
        listeCalques.ensureIndexIsVisible(dernier);
        zoneDessin.afficherCalque(calque);
    }

    private void actualiserCalqueSelectionne()
    {
        int index = listeCalques.getSelectedIndex();
        Calque calque = listeCalques.getSelectedValue();
        boolean selection = calque != null;
        zoneDessin.selectionnerCalque(calque);

        miseAJourControles = true;
        opacite.setValue(selection ? calque.getOpacite() : 50);
        visible.setSelected(selection && calque.estVisible());
        miseAJourControles = false;

        valeurOpacite.setText(selection ? "Opacité " + calque.getOpacite() + " %" : "Opacité");
        opacite.setEnabled(selection);
        visible.setEnabled(selection);
        retirer.setEnabled(selection);
        monter.setEnabled(selection && index < calques.size() - 1);
        descendre.setEnabled(index > 0);
    }

    private void modifierOpacite()
    {
        Calque calque = listeCalques.getSelectedValue();
        if (!miseAJourControles && calque != null) {
            calque.setOpacite(opacite.getValue());
            valeurOpacite.setText("Opacité " + calque.getOpacite() + " %");
            zoneDessin.repaint();
        }
    }

    private void modifierVisibilite()
    {
        Calque calque = listeCalques.getSelectedValue();
        if (calque != null) {
            calque.setVisible(visible.isSelected());
            zoneDessin.repaint();
        }
    }

    private void changerOrdre(int direction)
    {
        int index = listeCalques.getSelectedIndex();
        int destination = index + direction;
        if (index < 0 || destination < 0 || destination >= calques.size())
            return;

        // La liste et le dessin suivent le même ordre, du calque du fond vers le premier plan.
        Calque calque = calques.remove(index);
        calques.add(destination, calque);
        listeCalques.setSelectedIndex(destination);
        listeCalques.ensureIndexIsVisible(destination);
        zoneDessin.repaint();
    }

    private void retirerCalque()
    {
        int index = listeCalques.getSelectedIndex();
        if (index >= 0) {
            calques.remove(index);
            if (!calques.isEmpty())
                listeCalques.setSelectedIndex(Math.min(index, calques.size() - 1));
            zoneDessin.repaint();
        }
    }

    private void actualiserBoutonsDessin()
    {
        boolean contientTraits = zoneDessin.contientTraits();
        annuler.setEnabled(contientTraits);
        effacer.setEnabled(contientTraits);
        enregistrer.setEnabled(contientTraits);
    }

    private void effacerTraits()
    {
        int reponse = JOptionPane.showConfirmDialog(this, "Effacer tous les traits du dessin ?",
                "Effacer les traits", JOptionPane.YES_NO_OPTION);
        if (reponse == JOptionPane.YES_OPTION)
            zoneDessin.effacerTraits();
    }

    private void enregistrerDessin()
    {
        JFileChooser destination = new JFileChooser();
        destination.setDialogTitle("Choisir un dossier de destination");
        destination.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (destination.showDialog(this, "Enregistrer ici") != JFileChooser.APPROVE_OPTION)
            return;

        try {
            Path fichier = Extraction.enregistrerPngNumerote(zoneDessin.creerImageDessin(),
                    destination.getSelectedFile().toPath(), "calque");
            JOptionPane.showMessageDialog(this, "Dessin enregistré dans " + fichier.toAbsolutePath());
        } catch (IOException | IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Enregistrement impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class ImageDisponible
    {
        private final String nom;
        private final BufferedImage image;
        private final ImageIcon miniature;

        ImageDisponible(String nom, BufferedImage image)
        {
            this.nom = nom;
            this.image = image;
            miniature = PanneauResultats.creerMiniature(image);
        }
    }

    private static class RenduImageDisponible extends DefaultListCellRenderer
    {
        @Override
        public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
                boolean selectionne, boolean focus)
        {
            ImageDisponible entree = (ImageDisponible) valeur;
            JLabel etiquette = (JLabel) super.getListCellRendererComponent(
                    liste, entree.nom, index, selectionne, focus);
            etiquette.setIcon(entree.miniature);
            etiquette.setIconTextGap(10);
            etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            return etiquette;
        }
    }
}
