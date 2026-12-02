package vue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.JSpinner;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import controlleur.Controller;
import metier.Calque;
import metier.Dessin;
import metier.DocumentCalques;

/**
 * Vue Swing d'un document de calques.
 *
 * Elle collecte les actions de l'utilisateur et les transmet au contrôleur.
 * Les objets {@link Calque} sont uniquement lus pour alimenter les composants
 * et dessiner la toile.
 */
class PanneauCalque extends JPanel
{
    private static final DataFlavor FORMAT_TRAITS = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType
            + ";class=" + Dessin.CopieTraits.class.getName(), "Traits du dessin");

    private final Controller controleur;
    private final DocumentCalques document;
    private final Dessin dessin;
    private final DefaultListModel<ImageDisponible> images;
    private final JList<ImageDisponible> listeImages;
    private final DefaultListModel<Calque> calques = new DefaultListModel<>();
    private final JList<Calque> listeCalques = new ListeCalques(calques);
    private final JButton ajouterCalque = new JButton("Ajouter au calque");
    private final JButton retirer = new JButton("Retirer");
    private final JButton renommerCalque = new JButton("Renommer");
    private final JButton monter = new JButton("Monter");
    private final JButton descendre = new JButton("Descendre");
    private final JButton annuler = new JButton("Annuler le dernier trait");
    private final JButton effacer = new JButton("Effacer les traits");
    private final JButton supprimerSelection = new JButton("Supprimer");
    private final JButton enregistrer = new JButton("Enregistrer les calques");
    private final JCheckBox visible = new JCheckBox("Visible");
    private final JSlider opacite = new JSlider(0, 100, 50);
    private final JLabel valeurOpacite = new JLabel("Opacité");
    private final JSpinner echelleCalque = new JSpinner(new SpinnerNumberModel(100, 10, 500, 10));
    private final ZoneDessin zoneDessin;
    private final JScrollPane defilementDessin;
    private final JButton copierDessin = new JButton("Copier le dessin");
    private final JRadioButton selection = new JRadioButton("Sélection");
    private final JCheckBox afficherTraits = new JCheckBox("Afficher les traits", true);
    private final JPanel reglageGomme = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
    private final JLabel niveauZoom = new JLabel("100 %");
    private final JButton zoomAvant = new JButton("+");
    private final JButton zoomArriere = new JButton("−");
    private int zoom = 100;
    private Color couleurStylo = Color.BLACK;
    private boolean copierDepuisImages;
    private boolean miseAJourControles;

    PanneauCalque(Controller controleur)
    {
        this(controleur, new DefaultListModel<>());
    }

    private PanneauCalque(Controller controleur, DefaultListModel<ImageDisponible> images)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.document = controleur.creerDocumentCalques();
        this.dessin = controleur.creerDessin();
        this.images = images;
        listeImages = new JList<>(images);
        zoneDessin = new ZoneDessin(controleur, document, dessin, this::actualiserBoutonsDessin);
        defilementDessin = new JScrollPane(zoneDessin) {
            @Override
            protected void processMouseWheelEvent(MouseWheelEvent evenement)
            {
                if (evenement.isControlDown()) {
                    Point point = SwingUtilities.convertPoint(this, evenement.getPoint(), getViewport());
                    if (getViewport().contains(point))
                        changerZoom(-25 * evenement.getWheelRotation(), point);
                    evenement.consume();
                } else {
                    super.processMouseWheelEvent(evenement);
                }
            }
        };

        JPanel toile = new JPanel(new BorderLayout());
        toile.setBorder(BorderFactory.createTitledBorder("Zone de dessin"));
        toile.add(defilementDessin, BorderLayout.CENTER);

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
        add(creerBarreOutils(), BorderLayout.NORTH);
        add(contenu, BorderLayout.CENTER);

        annuler.addActionListener(evenement -> zoneDessin.annulerTrait());
        effacer.addActionListener(evenement -> effacerTraits());
        enregistrer.addActionListener(evenement -> enregistrerDessin());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "terminerTrace");
        getActionMap().put("terminerTrace", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement)
            {
                zoneDessin.terminerTrace();
                zoneDessin.annulerSelection();
            }
        });
        ajouterRaccourci(KeyEvent.VK_C, "copier", () -> copier(false));
        ajouterRaccourci(KeyEvent.VK_V, "coller", this::coller);
        ajouterRaccourci(KeyEvent.VK_DELETE, 0, "supprimerSelection", zoneDessin::supprimerSelection);

        actualiserCalqueSelectionne();
        actualiserBoutonsDessin();
    }

    PanneauCalque nouveauPanneau()
    {
        return new PanneauCalque(controleur, images);
    }

    private JPanel creerBarreOutils()
    {
        JPanel barre = new JPanel(new GridLayout(3, 1));
        JPanel modes = creerModes();
        barre.add(modes);
        barre.add(creerReglagesStylo());
        JPanel outils = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton copier = new JButton("Copier");
        copier.addActionListener(evenement -> copier(false));
        copierDessin.addActionListener(evenement -> copier(true));
        JButton coller = new JButton("Coller");
        coller.addActionListener(evenement -> coller());
        outils.add(copier);
        outils.add(copierDessin);
        outils.add(coller);

        zoomArriere.setToolTipText("Dézoomer");
        zoomAvant.setToolTipText("Zoomer");
        zoomArriere.addActionListener(evenement -> changerZoom(-25));
        zoomAvant.addActionListener(evenement -> changerZoom(25));
        outils.add(zoomArriere);
        outils.add(niveauZoom);
        outils.add(zoomAvant);
        JSpinner taille = new JSpinner(new SpinnerNumberModel(ZoneDessin.TAILLE_GOMME_INITIALE, 1, 200, 1));
        taille.addChangeListener(evenement -> zoneDessin.changerTailleGomme((Integer) taille.getValue()));
        JLabel labelTaille = new JLabel("Taille de la gomme (px)");
        labelTaille.setLabelFor(taille);
        reglageGomme.add(labelTaille);
        reglageGomme.add(taille);
        reglageGomme.setVisible(false);
        modes.add(reglageGomme);
        barre.add(outils);
        return barre;
    }

    private JPanel creerModes()
    {
        JRadioButton dessin = new JRadioButton("Dessin", true);
        JRadioButton deplacement = new JRadioButton("Déplacer");
        JRadioButton gomme = new JRadioButton("Gomme");
        gomme.setToolTipText("Clique ou fais glisser pour effacer une partie des traits.");
        ButtonGroup modes = new ButtonGroup();
        modes.add(dessin);
        modes.add(deplacement);
        modes.add(gomme);
        modes.add(selection);
        selection.setToolTipText("Clique sur un trait ou trace un rectangle. Fais glisser la sélection pour la déplacer.");
        dessin.addActionListener(evenement -> changerMode(ZoneDessin.Mode.DESSIN));
        deplacement.addActionListener(evenement -> changerMode(ZoneDessin.Mode.DEPLACEMENT));
        gomme.addActionListener(evenement -> changerMode(ZoneDessin.Mode.GOMME));
        selection.addActionListener(evenement -> changerMode(ZoneDessin.Mode.SELECTION));

        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panneau.add(dessin);
        panneau.add(deplacement);
        panneau.add(gomme);
        panneau.add(selection);
        return panneau;
    }

    private JPanel creerReglagesStylo()
    {
        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel echantillon = new JLabel();
        echantillon.setOpaque(true);
        echantillon.setBackground(couleurStylo);
        echantillon.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        echantillon.setPreferredSize(new Dimension(14, 14));
        JButton couleur = new JButton("Couleur");
        couleur.addActionListener(evenement -> {
            Color choix = JColorChooser.showDialog(this, "Couleur du stylo", couleurStylo);
            if (choix != null) {
                couleurStylo = choix;
                echantillon.setBackground(choix);
                zoneDessin.changerCouleur(choix);
            }
        });
        panneau.add(couleur);
        panneau.add(echantillon);
        JSpinner largeur = new JSpinner(new SpinnerNumberModel(2, 1, 50, 1));
        largeur.addChangeListener(evenement -> zoneDessin.changerLargeur((Integer) largeur.getValue()));
        JLabel labelLargeur = new JLabel("Largeur (px)");
        labelLargeur.setLabelFor(largeur);
        panneau.add(labelLargeur);
        panneau.add(largeur);
        afficherTraits.addActionListener(evenement -> zoneDessin.afficherTraits(afficherTraits.isSelected()));
        panneau.add(afficherTraits);
        supprimerSelection.setToolTipText("Supprimer les traits sélectionnés (Suppr)");
        supprimerSelection.addActionListener(evenement -> zoneDessin.supprimerSelection());
        panneau.add(supprimerSelection);
        return panneau;
    }

    private void changerMode(ZoneDessin.Mode mode)
    {
        zoneDessin.changerMode(mode);
        reglageGomme.setVisible(mode == ZoneDessin.Mode.GOMME);
    }

    private void changerZoom(int variation)
    {
        Dimension visible = defilementDessin.getViewport().getExtentSize();
        changerZoom(variation, new Point(visible.width / 2, visible.height / 2));
    }

    private void changerZoom(int variation, Point point)
    {
        int ancienZoom = zoom;
        zoom = Math.max(25, Math.min(300, zoom + variation));
        if (zoom == ancienZoom)
            return;
        JViewport vue = defilementDessin.getViewport();
        Dimension visible = vue.getExtentSize();
        Point origine = vue.getViewPosition();
        double rapport = (double) zoom / ancienZoom;

        zoneDessin.changerZoom(zoom / 100.0);
        Dimension taille = zoneDessin.getPreferredSize();
        vue.setViewSize(new Dimension(Math.max(taille.width, visible.width), Math.max(taille.height, visible.height)));
        // On garde le point visé par la souris, ou le centre avec les boutons de zoom.
        int x = (int) Math.round((origine.x + point.x) * rapport - point.x);
        int y = (int) Math.round((origine.y + point.y) * rapport - point.y);
        vue.setViewPosition(new Point(Math.max(0, Math.min(x, taille.width - visible.width)),
                Math.max(0, Math.min(y, taille.height - visible.height))));
        niveauZoom.setText(zoom + " %");
        zoomArriere.setEnabled(zoom > 25);
        zoomAvant.setEnabled(zoom < 300);
    }

    private void ajouterRaccourci(int touche, String nom, Runnable action)
    {
        ajouterRaccourci(touche, InputEvent.CTRL_DOWN_MASK, nom, action);
    }

    private void ajouterRaccourci(int touche, int modificateurs, String nom, Runnable action)
    {
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(touche, modificateurs), nom);
        getActionMap().put(nom, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { action.run(); }
        });
    }

    private void copier(boolean dessinSeulement)
    {
        try {
            copier(Toolkit.getDefaultToolkit().getSystemClipboard(), dessinSeulement);
        } catch (IllegalArgumentException | IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Copie impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    void copier(Clipboard pressePapiers, boolean dessinSeulement)
    {
        if (dessinSeulement || zoneDessin.contientSelection()) {
            pressePapiers.setContents(new ContenuPressePapiers(zoneDessin.copierTraits(dessinSeulement)), null);
            return;
        }

        Calque calque = listeCalques.getSelectedValue();
        ImageDisponible disponible = listeImages.getSelectedValue();
        BufferedImage image;
        if (disponible != null && (copierDepuisImages || calque == null))
            image = disponible.image;
        else if (calque != null)
            image = calque.getImage();
        else if (zoneDessin.contientTraits()) {
            pressePapiers.setContents(new ContenuPressePapiers(zoneDessin.copierTraits(true)), null);
            return;
        }
        else
            throw new IllegalArgumentException("Sélectionne une image ou trace un dessin à copier.");

        pressePapiers.setContents(new ContenuPressePapiers(image), null);
    }

    private void coller()
    {
        try {
            coller(Toolkit.getDefaultToolkit().getSystemClipboard());
        } catch (IOException | UnsupportedFlavorException | IllegalArgumentException | IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Collage impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    void coller(Clipboard pressePapiers) throws IOException, UnsupportedFlavorException
    {
        Transferable transfert = pressePapiers.getContents(null);
        if (transfert != null && transfert.isDataFlavorSupported(FORMAT_TRAITS)) {
            Dessin.CopieTraits copie = (Dessin.CopieTraits) transfert.getTransferData(FORMAT_TRAITS);
            selection.setSelected(true);
            afficherTraits.setSelected(true);
            reglageGomme.setVisible(false);
            zoneDessin.collerTraits(copie);
            return;
        }
        if (transfert == null || !transfert.isDataFlavorSupported(DataFlavor.imageFlavor))
            throw new IllegalArgumentException("Le presse-papiers ne contient ni traits ni image.");
        ImageIcon contenu = new ImageIcon((Image) transfert.getTransferData(DataFlavor.imageFlavor));
        if (contenu.getIconWidth() <= 0 || contenu.getIconHeight() <= 0)
            throw new IllegalArgumentException("Impossible de lire l’image du presse-papiers.");

        BufferedImage image = new BufferedImage(contenu.getIconWidth(), contenu.getIconHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = image.createGraphics();
        dessin.drawImage(contenu.getImage(), 0, 0, null);
        dessin.dispose();
        ajouterImage("Image collée", image);
        listeImages.setSelectedIndex(images.size() - 1);
        ajouterImageAuCalque();
    }

    private JPanel creerPanneauImages()
    {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Images disponibles"));
        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeImages.setCellRenderer(new RenduImageDisponible());
        listeImages.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evenement)
            {
                copierDepuisImages = true;
                zoneDessin.annulerSelection();
            }
        });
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
        listeCalques.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        listeCalques.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "deselectionner");
        listeCalques.getActionMap().put("deselectionner", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { listeCalques.clearSelection(); }
        });
        listeCalques.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evenement)
            {
                copierDepuisImages = false;
                zoneDessin.annulerSelection();
            }
        });
        listeCalques.addListSelectionListener(evenement -> {
            if (!evenement.getValueIsAdjusting())
                actualiserCalqueSelectionne();
        });
        panneau.add(new JScrollPane(listeCalques), BorderLayout.CENTER);

        JPanel commandes = new JPanel();
        commandes.setLayout(new BoxLayout(commandes, BoxLayout.Y_AXIS));
        JPanel transparence = new JPanel(new BorderLayout());
        valeurOpacite.setLabelFor(opacite);
        transparence.add(valeurOpacite, BorderLayout.WEST);
        transparence.add(opacite, BorderLayout.CENTER);
        transparence.add(visible, BorderLayout.EAST);
        commandes.add(transparence);

        JPanel tailleCalque = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        JLabel labelEchelle = new JLabel("Taille (%)");
        labelEchelle.setLabelFor(echelleCalque);
        tailleCalque.add(labelEchelle);
        tailleCalque.add(echelleCalque);
        commandes.add(tailleCalque);

        JPanel ordre = new JPanel(new GridLayout(2, 2, 4, 2));
        ordre.add(descendre);
        ordre.add(monter);
        ordre.add(renommerCalque);
        ordre.add(retirer);
        commandes.add(ordre);
        panneau.add(commandes, BorderLayout.SOUTH);

        opacite.addChangeListener(evenement -> modifierOpacite());
        echelleCalque.addChangeListener(evenement -> modifierEchelle());
        opacite.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent evenement)
            {
                if (SwingUtilities.isLeftMouseButton(evenement) && opacite.isEnabled())
                    modifierOpacite();
            }
        });
        visible.addActionListener(evenement -> modifierVisibilite());
        monter.addActionListener(evenement -> changerOrdre(1));
        descendre.addActionListener(evenement -> changerOrdre(-1));
        renommerCalque.addActionListener(evenement -> demanderNomCalque());
        retirer.addActionListener(evenement -> retirerCalques());
        return panneau;
    }

    void ajouterImage(String nom, BufferedImage image)
    {
        images.addElement(new ImageDisponible(nom, image));
    }

    private void importerImages()
    {
        JFileChooser selecteur = new JFileChooser(new File("images"));
        selecteur.setMultiSelectionEnabled(true);
        selecteur.setAcceptAllFileFilterUsed(false);
        selecteur.setFileFilter(new FileNameExtensionFilter(
                "Images PNG, JPEG ou fichiers CALQUE", "png", "jpg", "jpeg", "calque"));
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        for (File fichier : selecteur.getSelectedFiles()) {
            try {
                ajouterImage(fichier.getName(), controleur.importerImageCalque(fichier));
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

        Calque calque = controleur.ajouterCalque(document, entree.nom, entree.image);
        synchroniserCalques();
        int dernier = calques.size() - 1;
        listeCalques.setSelectedIndex(dernier);
        listeCalques.ensureIndexIsVisible(dernier);
        zoneDessin.afficherCalque(calque);
        actualiserBoutonsDessin();
    }

    /** Reconstruit le modèle de liste Swing depuis le modèle métier. */
    private void synchroniserCalques()
    {
        calques.clear();
        for (Calque calque : document.getCalques())
            calques.addElement(calque);
    }

    private void actualiserCalqueSelectionne()
    {
        int index = listeCalques.getSelectedIndex();
        List<Calque> calquesSelectionnes = listeCalques.getSelectedValuesList();
        boolean selection = !calquesSelectionnes.isEmpty();
        boolean calqueUnique = calquesSelectionnes.size() == 1;
        controleur.selectionnerCalques(document, listeCalques.getSelectedIndices());
        zoneDessin.repaint();

        miseAJourControles = true;
        int valeur = selection ? calquesSelectionnes.get(0).getOpacite() : 50;
        opacite.setValue(valeur);
        echelleCalque.setValue(calqueUnique ? calquesSelectionnes.get(0).getEchelle() : 100);
        boolean opacitesMixtes = false;
        boolean tousVisibles = selection;
        for (Calque calque : calquesSelectionnes) {
            opacitesMixtes |= calque.getOpacite() != valeur;
            tousVisibles &= calque.estVisible();
        }
        visible.setSelected(tousVisibles);
        miseAJourControles = false;

        if (opacitesMixtes)
            valeurOpacite.setText("Opacités mixtes");
        else
            valeurOpacite.setText(selection ? "Opacité " + valeur + " %" : "Opacité");
        opacite.setEnabled(selection);
        echelleCalque.setEnabled(calqueUnique);
        visible.setEnabled(selection);
        retirer.setEnabled(selection);
        renommerCalque.setEnabled(calqueUnique);
        monter.setEnabled(calqueUnique && index < calques.size() - 1);
        descendre.setEnabled(calqueUnique && index > 0);
    }

    private void modifierOpacite()
    {
        if (!miseAJourControles && !listeCalques.isSelectionEmpty()) {
            int valeur = opacite.getValue();
            controleur.modifierOpacite(document, listeCalques.getSelectedIndices(), valeur);
            valeurOpacite.setText("Opacité " + valeur + " %");
            zoneDessin.repaint();
        }
    }

    private void modifierEchelle()
    {
        if (!miseAJourControles && listeCalques.getSelectedIndices().length == 1) {
            Calque calque = listeCalques.getSelectedValue();
            controleur.modifierEchelle(document, listeCalques.getSelectedIndex(),
                    (Integer) echelleCalque.getValue());
            zoneDessin.afficherCalque(calque);
        }
    }

    private void modifierVisibilite()
    {
        controleur.modifierVisibilite(document, listeCalques.getSelectedIndices(), visible.isSelected());
        zoneDessin.repaint();
    }

    private void changerOrdre(int direction)
    {
        int index = listeCalques.getSelectedIndex();
        int destination = index + direction;
        if (index < 0 || destination < 0 || destination >= calques.size())
            return;

        // La liste et le dessin suivent le même ordre, du fond vers le premier plan.
        controleur.changerOrdreCalque(document, index, destination);
        synchroniserCalques();
        listeCalques.setSelectedIndex(destination);
        listeCalques.ensureIndexIsVisible(destination);
        zoneDessin.repaint();
    }

    private void demanderNomCalque()
    {
        int index = listeCalques.getSelectedIndex();
        if (index < 0)
            return;
        String nom = JOptionPane.showInputDialog(this, "Nom du calque actif", calques.get(index).getNom());
        if (nom != null && !nom.isBlank())
            renommerCalque(index, nom.strip());
    }

    void renommerCalque(int index, String nom)
    {
        controleur.renommerCalque(document, index, nom);
        synchroniserCalques();
        listeCalques.setSelectedIndex(index);
    }

    private void retirerCalques()
    {
        int[] indices = listeCalques.getSelectedIndices();
        if (indices.length == 0)
            return;
        listeCalques.clearSelection();
        controleur.retirerCalques(document, indices);
        synchroniserCalques();
        if (!calques.isEmpty())
            listeCalques.setSelectedIndex(Math.min(indices[0], calques.size() - 1));
        zoneDessin.repaint();
        actualiserBoutonsDessin();
    }

    private void actualiserBoutonsDessin()
    {
        boolean contientTraits = zoneDessin.contientTraits();
        annuler.setEnabled(contientTraits);
        effacer.setEnabled(contientTraits);
        enregistrer.setEnabled(contientTraits || document.getNombreCalques() > 0);
        copierDessin.setEnabled(contientTraits);
        supprimerSelection.setEnabled(zoneDessin.contientSelection());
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
            Dimension taille = zoneDessin.getTailleDessin();
            Path fichier = controleur.enregistrerCalque(document, dessin,
                    taille.width, taille.height, destination.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(this,
                    "Projet de calques enregistré dans " + fichier.toAbsolutePath());
        } catch (IOException | IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Enregistrement impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class ListeCalques extends JList<Calque>
    {
        ListeCalques(DefaultListModel<Calque> calques) { super(calques); }

        @Override
        protected void processMouseEvent(MouseEvent evenement)
        {
            if (evenement.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(evenement)) {
                int index = locationToIndex(evenement.getPoint());
                Rectangle cellule = index < 0 ? null : getCellBounds(index, index);
                // Swing renvoie la cellule la plus proche, y compris sous le dernier calque.
                if (cellule == null || !cellule.contains(evenement.getPoint())) {
                    clearSelection();
                    requestFocusInWindow();
                    evenement.consume();
                    return;
                }
            }
            super.processMouseEvent(evenement);
        }
    }

    private static class ContenuPressePapiers implements Transferable
    {
        private final BufferedImage image;
        private final Dessin.CopieTraits traits;

        ContenuPressePapiers(BufferedImage image)
        {
            this.image = image;
            this.traits = null;
        }

        ContenuPressePapiers(Dessin.CopieTraits traits)
        {
            this.image = null;
            this.traits = traits;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors()
        {
            return traits == null ? new DataFlavor[] {DataFlavor.imageFlavor}
                    : new DataFlavor[] {FORMAT_TRAITS, DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor format)
        {
            return DataFlavor.imageFlavor.equals(format) || (traits != null && FORMAT_TRAITS.equals(format));
        }

        @Override
        public Object getTransferData(DataFlavor format) throws UnsupportedFlavorException
        {
            if (!isDataFlavorSupported(format))
                throw new UnsupportedFlavorException(format);
            if (FORMAT_TRAITS.equals(format))
                return traits;
            return traits == null ? image : traits.creerImage();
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
