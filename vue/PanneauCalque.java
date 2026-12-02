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
    /** Type privé de presse-papiers utilisé pour conserver les formes vectorielles. */
    private static final DataFlavor FORMAT_TRAITS = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType
            + ";class=" + Dessin.CopieTraits.class.getName(), "Traits du dessin");

    /** Façade MVC par laquelle transitent toutes les commandes utilisateur. */
    private final Controller controleur;

    /** Pile métier des images superposées dans cet onglet. */
    private final DocumentCalques document;

    /** Modèle métier des traits vectoriels de cet onglet. */
    private final Dessin dessin;

    /** Catalogue Swing d'images partagé entre tous les onglets de travail. */
    private final DefaultListModel<ImageDisponible> images;

    /** Liste visuelle du catalogue d'images disponibles. */
    private final JList<ImageDisponible> listeImages;

    /** Adaptateur Swing reconstruit à partir du document métier. */
    private final DefaultListModel<Calque> calques = new DefaultListModel<>();

    /** Liste des calques actifs, avec gestion personnalisée des clics hors cellule. */
    private final JList<Calque> listeCalques = new ListeCalques(calques);

    /** Ajoute l'image du catalogue sélectionnée à la pile active. */
    private final JButton ajouterCalque = new JButton("Ajouter au calque");

    /** Retire tous les calques sélectionnés. */
    private final JButton retirer = new JButton("Retirer");

    /** Ouvre le dialogue de renommage du calque unique sélectionné. */
    private final JButton renommerCalque = new JButton("Renommer");

    /** Monte le calque d'un niveau vers le premier plan. */
    private final JButton monter = new JButton("Monter");

    /** Descend le calque d'un niveau vers le fond. */
    private final JButton descendre = new JButton("Descendre");

    /** Retire la dernière forme vectorielle ajoutée. */
    private final JButton annuler = new JButton("Annuler le dernier trait");

    /** Efface l'ensemble des traits après confirmation. */
    private final JButton effacer = new JButton("Effacer les traits");

    /** Supprime uniquement les traits actuellement sélectionnés. */
    private final JButton supprimerSelection = new JButton("Supprimer");

    /** Enregistre la pile, ses propriétés et le dessin dans un fichier CALQUE. */
    private final JButton enregistrer = new JButton("Enregistrer les calques");

    /** État de visibilité appliqué aux calques choisis. */
    private final JCheckBox visible = new JCheckBox("Visible");

    /** Curseur d'opacité exprimé en pourcentage. */
    private final JSlider opacite = new JSlider(0, 100, 50);

    /** Libellé qui affiche une valeur unique ou « Opacités mixtes ». */
    private final JLabel valeurOpacite = new JLabel("Opacité");

    /** Facteur d'échelle du calque unique sélectionné. */
    private final JSpinner echelleCalque = new JSpinner(new SpinnerNumberModel(100, 10, 500, 10));

    /** Toile chargée du rendu et des interactions de souris. */
    private final ZoneDessin zoneDessin;

    /** Conteneur défilable de la toile, également responsable du Ctrl+molette. */
    private final JScrollPane defilementDessin;

    /** Copie tous les traits, indépendamment de la sélection courante. */
    private final JButton copierDessin = new JButton("Copier le dessin");

    /** Bouton de mode conservé comme champ pour être activé lors d'un collage. */
    private final JRadioButton selection = new JRadioButton("Sélection");

    /** Permet de masquer les traits sans les effacer du modèle. */
    private final JCheckBox afficherTraits = new JCheckBox("Afficher les traits", true);

    /** Sous-panneau visible uniquement lorsque l'outil gomme est actif. */
    private final JPanel reglageGomme = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));

    /** Valeur textuelle du zoom actuellement appliqué. */
    private final JLabel niveauZoom = new JLabel("100 %");

    /** Bouton d'augmentation du zoom par pas de 25 %. */
    private final JButton zoomAvant = new JButton("+");

    /** Bouton de diminution du zoom par pas de 25 %. */
    private final JButton zoomArriere = new JButton("−");

    /** Zoom entier compris entre 25 et 300. */
    private int zoom = 100;

    /** Couleur choisie pour les prochains traits et pour l'échantillon. */
    private Color couleurStylo = Color.BLACK;

    /** Départage la liste d'images et la liste de calques lors d'une copie. */
    private boolean copierDepuisImages;

    /** Empêche les listeners de modifier le métier pendant un rafraîchissement Swing. */
    private boolean miseAJourControles;

    /** Crée le premier onglet avec un catalogue d'images initialement vide. */
    PanneauCalque(Controller controleur)
    {
        this(controleur, new DefaultListModel<>());
    }

    /** Crée un document indépendant tout en réutilisant le catalogue partagé. */
    private PanneauCalque(Controller controleur, DefaultListModel<ImageDisponible> images)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        // Chaque onglet possède sa propre pile et son propre dessin vectoriel.
        this.document = controleur.creerDocumentCalques();
        this.dessin = controleur.creerDessin();
        this.images = images;
        listeImages = new JList<>(images);
        zoneDessin = new ZoneDessin(controleur, document, dessin, this::actualiserBoutonsDessin);
        // La sous-classe intercepte uniquement Ctrl+molette; le défilement normal reste natif.
        defilementDessin = new JScrollPane(zoneDessin) {
            @Override
            protected void processMouseWheelEvent(MouseWheelEvent evenement)
            {
                if (evenement.isControlDown()) {
                    // Convertit le point de la molette dans le repère du viewport.
                    Point point = SwingUtilities.convertPoint(this, evenement.getPoint(), getViewport());

                    // Le zoom n'agit que si la souris se trouve réellement au-dessus de la toile visible.
                    if (getViewport().contains(point))
                        changerZoom(-25 * evenement.getWheelRotation(), point);
                    // Empêche l'événement de faire défiler en plus du zoom.
                    evenement.consume();
                } else {
                    super.processMouseWheelEvent(evenement);
                }
            }
        };

        // Partie gauche : la grande zone de composition défilable.
        JPanel toile = new JPanel(new BorderLayout());
        toile.setBorder(BorderFactory.createTitledBorder("Zone de dessin"));
        toile.add(defilementDessin, BorderLayout.CENTER);

        // Commandes globales du dessin, empilées sous les deux listes latérales.
        JPanel commandesDessin = new JPanel(new GridLayout(0, 1, 0, 4));
        commandesDessin.add(annuler);
        commandesDessin.add(effacer);
        commandesDessin.add(enregistrer);
        // Partie droite : catalogue d'images, pile active et actions globales.
        JPanel colonne = new JPanel(new BorderLayout(0, 6));
        JPanel listes = new JPanel(new GridLayout(2, 1, 0, 6));
        listes.add(creerPanneauImages());
        listes.add(creerPanneauCalques());
        colonne.add(listes, BorderLayout.CENTER);
        colonne.add(commandesDessin, BorderLayout.SOUTH);
        // Une largeur stable empêche les listes d'écraser la toile.
        colonne.setPreferredSize(new Dimension(300, 600));
        colonne.setMinimumSize(new Dimension(280, 320));

        // Le séparateur permet à l'utilisateur de choisir la place accordée aux listes.
        JSplitPane contenu = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, toile, colonne);
        contenu.setResizeWeight(1);
        add(creerBarreOutils(), BorderLayout.NORTH);
        add(contenu, BorderLayout.CENTER);

        // Connexion des boutons aux méthodes de la toile ou du panneau.
        annuler.addActionListener(evenement -> zoneDessin.annulerTrait());
        effacer.addActionListener(evenement -> effacerTraits());
        enregistrer.addActionListener(evenement -> enregistrerDessin());
        // Échap termine à la fois un tracé incomplet et une sélection de traits.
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
        // Raccourcis classiques disponibles quel que soit le composant enfant ayant le focus.
        ajouterRaccourci(KeyEvent.VK_C, "copier", () -> copier(false));
        ajouterRaccourci(KeyEvent.VK_V, "coller", this::coller);
        ajouterRaccourci(KeyEvent.VK_DELETE, 0, "supprimerSelection", zoneDessin::supprimerSelection);

        // Place tous les contrôles dans un état cohérent avant le premier affichage.
        actualiserCalqueSelectionne();
        actualiserBoutonsDessin();
    }

    /** Fabrique un nouvel onglet vide qui partage seulement les images disponibles. */
    PanneauCalque nouveauPanneau()
    {
        return new PanneauCalque(controleur, images);
    }

    /** Assemble les trois lignes de commandes situées au-dessus de la toile. */
    private JPanel creerBarreOutils()
    {
        // Ligne 1 : modes; ligne 2 : style; ligne 3 : presse-papiers et zoom.
        JPanel barre = new JPanel(new GridLayout(3, 1));
        JPanel modes = creerModes();
        barre.add(modes);
        barre.add(creerReglagesStylo());
        JPanel outils = new JPanel(new FlowLayout(FlowLayout.LEFT));

        // Actions de presse-papiers.
        JButton copier = new JButton("Copier");
        copier.addActionListener(evenement -> copier(false));
        copierDessin.addActionListener(evenement -> copier(true));
        JButton coller = new JButton("Coller");
        coller.addActionListener(evenement -> coller());
        outils.add(copier);
        outils.add(copierDessin);
        outils.add(coller);

        // Commandes de zoom centrées sur la partie visible de la toile.
        zoomArriere.setToolTipText("Dézoomer");
        zoomAvant.setToolTipText("Zoomer");
        zoomArriere.addActionListener(evenement -> changerZoom(-25));
        zoomAvant.addActionListener(evenement -> changerZoom(25));
        outils.add(zoomArriere);
        outils.add(niveauZoom);
        outils.add(zoomAvant);
        // Réglage contextuel de la gomme, de 1 à 200 pixels logiques.
        JSpinner taille = new JSpinner(new SpinnerNumberModel(ZoneDessin.TAILLE_GOMME_INITIALE, 1, 200, 1));
        taille.addChangeListener(evenement -> zoneDessin.changerTailleGomme((Integer) taille.getValue()));
        JLabel labelTaille = new JLabel("Taille de la gomme (px)");
        labelTaille.setLabelFor(taille);
        reglageGomme.add(labelTaille);
        reglageGomme.add(taille);
        // Ce réglage apparaît et disparaît selon le mode choisi.
        reglageGomme.setVisible(false);
        modes.add(reglageGomme);
        barre.add(outils);
        return barre;
    }

    /** Crée les boutons radio mutuellement exclusifs qui pilotent la souris. */
    private JPanel creerModes()
    {
        // Le mode dessin est actif au démarrage pour permettre un tracé immédiat.
        JRadioButton dessin = new JRadioButton("Dessin", true);
        JRadioButton deplacement = new JRadioButton("Déplacer");
        JRadioButton gomme = new JRadioButton("Gomme");
        gomme.setToolTipText("Clique ou fais glisser pour effacer une partie des traits.");
        // ButtonGroup garantit qu'un seul outil reste sélectionné à la fois.
        ButtonGroup modes = new ButtonGroup();
        modes.add(dessin);
        modes.add(deplacement);
        modes.add(gomme);
        modes.add(selection);
        selection.setToolTipText("Clique sur un trait ou trace un rectangle. Fais glisser la sélection pour la déplacer.");
        // Chaque bouton transmet simplement le nouveau mode à ZoneDessin.
        dessin.addActionListener(evenement -> changerMode(ZoneDessin.Mode.DESSIN));
        deplacement.addActionListener(evenement -> changerMode(ZoneDessin.Mode.DEPLACEMENT));
        gomme.addActionListener(evenement -> changerMode(ZoneDessin.Mode.GOMME));
        selection.addActionListener(evenement -> changerMode(ZoneDessin.Mode.SELECTION));

        // FlowLayout conserve une barre compacte alignée à gauche.
        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panneau.add(dessin);
        panneau.add(deplacement);
        panneau.add(gomme);
        panneau.add(selection);
        return panneau;
    }

    /** Crée les contrôles de couleur, largeur, visibilité et suppression. */
    private JPanel creerReglagesStylo()
    {
        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));

        // Petit carré coloré qui montre la couleur actuelle sans ouvrir le dialogue.
        JLabel echantillon = new JLabel();
        echantillon.setOpaque(true);
        echantillon.setBackground(couleurStylo);
        echantillon.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        echantillon.setPreferredSize(new Dimension(14, 14));
        // JColorChooser renvoie null lorsque l'utilisateur annule le choix.
        JButton couleur = new JButton("Couleur");
        couleur.addActionListener(evenement -> {
            Color choix = JColorChooser.showDialog(this, "Couleur du stylo", couleurStylo);
            if (choix != null) {
                // Synchronise l'état du panneau, l'échantillon et la toile.
                couleurStylo = choix;
                echantillon.setBackground(choix);
                zoneDessin.changerCouleur(choix);
            }
        });
        panneau.add(couleur);
        panneau.add(echantillon);
        // La largeur est bornée pour éviter les valeurs nulles ou excessives.
        JSpinner largeur = new JSpinner(new SpinnerNumberModel(2, 1, 50, 1));
        largeur.addChangeListener(evenement -> zoneDessin.changerLargeur((Integer) largeur.getValue()));
        JLabel labelLargeur = new JLabel("Largeur (px)");
        labelLargeur.setLabelFor(largeur);
        panneau.add(labelLargeur);
        panneau.add(largeur);
        // Masquer les traits ne change pas leur présence dans le modèle.
        afficherTraits.addActionListener(evenement -> zoneDessin.afficherTraits(afficherTraits.isSelected()));
        panneau.add(afficherTraits);
        supprimerSelection.setToolTipText("Supprimer les traits sélectionnés (Suppr)");
        supprimerSelection.addActionListener(evenement -> zoneDessin.supprimerSelection());
        panneau.add(supprimerSelection);
        return panneau;
    }

    /** Applique le mode et affiche son éventuel réglage contextuel. */
    private void changerMode(ZoneDessin.Mode mode)
    {
        zoneDessin.changerMode(mode);
        reglageGomme.setVisible(mode == ZoneDessin.Mode.GOMME);
    }

    /** Modifie le zoom autour du centre du viewport lorsque l'action vient d'un bouton. */
    private void changerZoom(int variation)
    {
        Dimension visible = defilementDessin.getViewport().getExtentSize();
        changerZoom(variation, new Point(visible.width / 2, visible.height / 2));
    }

    /** Modifie le zoom tout en gardant fixe le point visé dans le viewport. */
    private void changerZoom(int variation, Point point)
    {
        // Conserve l'ancienne valeur pour calculer le rapport géométrique.
        int ancienZoom = zoom;

        // Le zoom reste compris entre 25 % et 300 %.
        zoom = Math.max(25, Math.min(300, zoom + variation));
        if (zoom == ancienZoom)
            return;
        // Le viewport indique la partie réellement visible du grand composant.
        JViewport vue = defilementDessin.getViewport();
        Dimension visible = vue.getExtentSize();
        Point origine = vue.getViewPosition();
        // Rapport multiplicatif entre l'ancienne et la nouvelle taille.
        double rapport = (double) zoom / ancienZoom;

        // La toile recalcule sa taille préférée avant le repositionnement.
        zoneDessin.changerZoom(zoom / 100.0);
        Dimension taille = zoneDessin.getPreferredSize();
        // La viewSize ne doit jamais devenir inférieure au viewport lui-même.
        vue.setViewSize(new Dimension(Math.max(taille.width, visible.width), Math.max(taille.height, visible.height)));
        // On garde le point visé par la souris, ou le centre avec les boutons de zoom.
        int x = (int) Math.round((origine.x + point.x) * rapport - point.x);
        int y = (int) Math.round((origine.y + point.y) * rapport - point.y);
        // Borne finalement la position pour rester dans la nouvelle surface défilable.
        vue.setViewPosition(new Point(Math.max(0, Math.min(x, taille.width - visible.width)),
                Math.max(0, Math.min(y, taille.height - visible.height))));
        // Les boutons sont désactivés lorsqu'une limite vient d'être atteinte.
        niveauZoom.setText(zoom + " %");
        zoomArriere.setEnabled(zoom > 25);
        zoomAvant.setEnabled(zoom < 300);
    }

    /** Ajoute par défaut un raccourci utilisant la touche Ctrl. */
    private void ajouterRaccourci(int touche, String nom, Runnable action)
    {
        ajouterRaccourci(touche, InputEvent.CTRL_DOWN_MASK, nom, action);
    }

    /** Enregistre une action nommée dans les InputMap et ActionMap de Swing. */
    private void ajouterRaccourci(int touche, int modificateurs, String nom, Runnable action)
    {
        // WHEN_ANCESTOR... rend le raccourci actif dans tous les composants descendants.
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(touche, modificateurs), nom);
        getActionMap().put(nom, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { action.run(); }
        });
    }

    /** Utilise le presse-papiers système et transforme les erreurs en dialogue. */
    private void copier(boolean dessinSeulement)
    {
        try {
            copier(Toolkit.getDefaultToolkit().getSystemClipboard(), dessinSeulement);
        } catch (IllegalArgumentException | IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Copie impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Choisit la donnée à copier selon la sélection et le composant ayant eu
     * le focus en dernier. Cette surcharge facilite aussi les tests unitaires.
     */
    void copier(Clipboard pressePapiers, boolean dessinSeulement)
    {
        // Une sélection de traits ou le bouton dédié a priorité sur les images.
        if (dessinSeulement || zoneDessin.contientSelection()) {
            pressePapiers.setContents(new ContenuPressePapiers(zoneDessin.copierTraits(dessinSeulement)), null);
            return;
        }

        // Récupère les choix des deux listes sans encore décider lequel utiliser.
        Calque calque = listeCalques.getSelectedValue();
        ImageDisponible disponible = listeImages.getSelectedValue();
        BufferedImage image;
        // Le dernier focus permet de copier l'image disponible plutôt que le calque actif.
        if (disponible != null && (copierDepuisImages || calque == null))
            image = disponible.image;
        else if (calque != null)
            image = calque.getImage();
        // Si aucune image n'est choisie, le dessin complet reste une source valable.
        else if (zoneDessin.contientTraits()) {
            pressePapiers.setContents(new ContenuPressePapiers(zoneDessin.copierTraits(true)), null);
            return;
        }
        else
            throw new IllegalArgumentException("Sélectionne une image ou trace un dessin à copier.");

        // ContenuPressePapiers expose l'image via le format standard de Java.
        pressePapiers.setContents(new ContenuPressePapiers(image), null);
    }

    /** Colle depuis le presse-papiers système et affiche une erreur conviviale. */
    private void coller()
    {
        try {
            coller(Toolkit.getDefaultToolkit().getSystemClipboard());
        } catch (IOException | UnsupportedFlavorException | IllegalArgumentException | IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Collage impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Colle prioritairement des traits internes, sinon une image standard. */
    void coller(Clipboard pressePapiers) throws IOException, UnsupportedFlavorException
    {
        Transferable transfert = pressePapiers.getContents(null);

        // Le format JVM local préserve les formes vectorielles et leurs couleurs.
        if (transfert != null && transfert.isDataFlavorSupported(FORMAT_TRAITS)) {
            Dessin.CopieTraits copie = (Dessin.CopieTraits) transfert.getTransferData(FORMAT_TRAITS);
            // Le collage bascule automatiquement dans le mode le plus adapté.
            selection.setSelected(true);
            afficherTraits.setSelected(true);
            reglageGomme.setVisible(false);
            zoneDessin.collerTraits(copie);
            return;
        }
        // Sans notre format privé, seule une image Java standard peut être acceptée.
        if (transfert == null || !transfert.isDataFlavorSupported(DataFlavor.imageFlavor))
            throw new IllegalArgumentException("Le presse-papiers ne contient ni traits ni image.");
        // ImageIcon fournit simplement les dimensions de l'objet Image reçu.
        ImageIcon contenu = new ImageIcon((Image) transfert.getTransferData(DataFlavor.imageFlavor));
        if (contenu.getIconWidth() <= 0 || contenu.getIconHeight() <= 0)
            throw new IllegalArgumentException("Impossible de lire l’image du presse-papiers.");

        // Convertit l'Image générique en BufferedImage ARGB exploitable par le métier.
        BufferedImage image = new BufferedImage(contenu.getIconWidth(), contenu.getIconHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = image.createGraphics();
        dessin.drawImage(contenu.getImage(), 0, 0, null);
        dessin.dispose();
        // Le collage ajoute l'image au catalogue puis directement à la pile active.
        ajouterImage("Image collée", image);
        listeImages.setSelectedIndex(images.size() - 1);
        ajouterImageAuCalque();
    }

    /** Construit le catalogue des images importées ou extraites. */
    private JPanel creerPanneauImages()
    {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Images disponibles"));

        // Une seule image disponible peut devenir un nouveau calque à la fois.
        listeImages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Le renderer ajoute la miniature à côté du nom.
        listeImages.setCellRenderer(new RenduImageDisponible());
        listeImages.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evenement)
            {
                // Une prochaine copie concernera prioritairement cette liste.
                copierDepuisImages = true;

                // Les sélections de traits et d'images sont volontairement exclusives.
                zoneDessin.annulerSelection();
            }
        });
        // Aucun ajout n'est possible tant que la liste ne possède pas de sélection.
        listeImages.addListSelectionListener(evenement -> ajouterCalque.setEnabled(!listeImages.isSelectionEmpty()));
        panneau.add(new JScrollPane(listeImages), BorderLayout.CENTER);

        // La première commande remplit le catalogue; la seconde remplit le document.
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

    /** Construit la liste des calques actifs et tous leurs contrôles. */
    private JPanel creerPanneauCalques()
    {
        JPanel panneau = new JPanel(new BorderLayout());
        panneau.setBorder(BorderFactory.createTitledBorder("Calques actifs"));
        // La sélection multiple permet d'agir simultanément sur opacité et visibilité.
        listeCalques.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        // Échap dans la liste vide explicitement la sélection de calques.
        listeCalques.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "deselectionner");
        listeCalques.getActionMap().put("deselectionner", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { listeCalques.clearSelection(); }
        });
        listeCalques.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evenement)
            {
                // Une prochaine copie concernera prioritairement un calque actif.
                copierDepuisImages = false;
                zoneDessin.annulerSelection();
            }
        });
        // Attend la fin d'un ajustement Swing pour ne synchroniser qu'une fois le modèle.
        listeCalques.addListSelectionListener(evenement -> {
            if (!evenement.getValueIsAdjusting())
                actualiserCalqueSelectionne();
        });
        panneau.add(new JScrollPane(listeCalques), BorderLayout.CENTER);

        // Les groupes de commandes sont empilés verticalement sous la liste.
        JPanel commandes = new JPanel();
        commandes.setLayout(new BoxLayout(commandes, BoxLayout.Y_AXIS));
        // Première ligne : libellé, curseur d'opacité et case de visibilité.
        JPanel transparence = new JPanel(new BorderLayout());
        valeurOpacite.setLabelFor(opacite);
        transparence.add(valeurOpacite, BorderLayout.WEST);
        transparence.add(opacite, BorderLayout.CENTER);
        transparence.add(visible, BorderLayout.EAST);
        commandes.add(transparence);

        // Deuxième ligne : mise à l'échelle du calque unique sélectionné.
        JPanel tailleCalque = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        JLabel labelEchelle = new JLabel("Taille (%)");
        labelEchelle.setLabelFor(echelleCalque);
        tailleCalque.add(labelEchelle);
        tailleCalque.add(echelleCalque);
        commandes.add(tailleCalque);

        // Dernières lignes : ordre de pile, renommage et suppression.
        JPanel ordre = new JPanel(new GridLayout(2, 2, 4, 2));
        ordre.add(descendre);
        ordre.add(monter);
        ordre.add(renommerCalque);
        ordre.add(retirer);
        commandes.add(ordre);
        panneau.add(commandes, BorderLayout.SOUTH);

        // Le ChangeListener fournit un aperçu continu pendant le glisser du curseur.
        opacite.addChangeListener(evenement -> modifierOpacite());
        echelleCalque.addChangeListener(evenement -> modifierEchelle());
        // Le mouseReleased force une dernière synchronisation à la valeur exacte.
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

    /** Ajoute une image au catalogue partagé sans encore créer de calque. */
    void ajouterImage(String nom, BufferedImage image)
    {
        images.addElement(new ImageDisponible(nom, image));
    }

    /** Ouvre une ou plusieurs images et les ajoute au catalogue. */
    private void importerImages()
    {
        // Le dossier d'exemples est le point de départ proposé.
        JFileChooser selecteur = new JFileChooser(new File("images"));

        // Plusieurs fichiers peuvent être importés en une seule opération.
        selecteur.setMultiSelectionEnabled(true);
        selecteur.setAcceptAllFileFilterUsed(false);
        // CALQUE est accepté : Extraction en lit l'aperçu composite.
        selecteur.setFileFilter(new FileNameExtensionFilter(
                "Images PNG, JPEG ou fichiers CALQUE", "png", "jpg", "jpeg", "calque"));
        if (selecteur.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
            return;

        // Chaque fichier est isolé afin qu'une erreur ne bloque pas les suivants.
        for (File fichier : selecteur.getSelectedFiles()) {
            try {
                ajouterImage(fichier.getName(), controleur.importerImageCalque(fichier));
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, fichier.getName() + " · " + e.getMessage(),
                        "Ouverture impossible", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Transforme l'image disponible sélectionnée en nouveau calque métier. */
    private void ajouterImageAuCalque()
    {
        ImageDisponible entree = listeImages.getSelectedValue();
        if (entree == null)
            return;

        // La création est confiée au contrôleur, puis la projection Swing est reconstruite.
        Calque calque = controleur.ajouterCalque(document, entree.nom, entree.image);
        synchroniserCalques();
        // Le nouveau calque se trouve toujours à la fin, donc au premier plan.
        int dernier = calques.size() - 1;
        listeCalques.setSelectedIndex(dernier);
        listeCalques.ensureIndexIsVisible(dernier);
        // La toile adapte ses dimensions et les boutons sont recalculés.
        zoneDessin.afficherCalque(calque);
        actualiserBoutonsDessin();
    }

    /** Reconstruit le modèle de liste Swing depuis le modèle métier. */
    private void synchroniserCalques()
    {
        // DefaultListModel appartient à Swing; il n'est pas la source de vérité.
        calques.clear();
        for (Calque calque : document.getCalques())
            calques.addElement(calque);
    }

    /** Synchronise la sélection métier et l'état de tous les contrôles. */
    private void actualiserCalqueSelectionne()
    {
        // L'indice unique sert aux commandes d'ordre; -1 signifie aucune sélection.
        int index = listeCalques.getSelectedIndex();
        List<Calque> calquesSelectionnes = listeCalques.getSelectedValuesList();
        boolean selection = !calquesSelectionnes.isEmpty();
        boolean calqueUnique = calquesSelectionnes.size() == 1;
        // Le contrôleur convertit les indices Swing en références métier.
        controleur.selectionnerCalques(document, listeCalques.getSelectedIndices());
        zoneDessin.repaint();

        // Le verrou bloque les ChangeListener pendant les setValue programmatiques.
        miseAJourControles = true;
        int valeur = selection ? calquesSelectionnes.get(0).getOpacite() : 50;
        opacite.setValue(valeur);
        echelleCalque.setValue(calqueUnique ? calquesSelectionnes.get(0).getEchelle() : 100);
        // Une sélection multiple peut contenir plusieurs opacités et visibilités.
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
        // Tous les contrôles sont activés selon le nombre exact de calques choisis.
        opacite.setEnabled(selection);
        echelleCalque.setEnabled(calqueUnique);
        visible.setEnabled(selection);
        retirer.setEnabled(selection);
        renommerCalque.setEnabled(calqueUnique);
        monter.setEnabled(calqueUnique && index < calques.size() - 1);
        descendre.setEnabled(calqueUnique && index > 0);
    }

    /** Applique la valeur du curseur à tous les calques choisis. */
    private void modifierOpacite()
    {
        // Ignore les appels provoqués par actualiserCalqueSelectionne.
        if (!miseAJourControles && !listeCalques.isSelectionEmpty()) {
            int valeur = opacite.getValue();
            controleur.modifierOpacite(document, listeCalques.getSelectedIndices(), valeur);
            valeurOpacite.setText("Opacité " + valeur + " %");
            zoneDessin.repaint();
        }
    }

    /** Applique l'échelle uniquement lorsqu'un seul calque est sélectionné. */
    private void modifierEchelle()
    {
        if (!miseAJourControles && listeCalques.getSelectedIndices().length == 1) {
            Calque calque = listeCalques.getSelectedValue();
            controleur.modifierEchelle(document, listeCalques.getSelectedIndex(),
                    (Integer) echelleCalque.getValue());
            // afficherCalque agrandit la toile si la nouvelle taille dépasse ses limites.
            zoneDessin.afficherCalque(calque);
        }
    }

    /** Affiche ou masque en une commande tous les calques choisis. */
    private void modifierVisibilite()
    {
        controleur.modifierVisibilite(document, listeCalques.getSelectedIndices(), visible.isSelected());
        zoneDessin.repaint();
    }

    /** Déplace le calque unique d'un niveau dans l'ordre de rendu. */
    private void changerOrdre(int direction)
    {
        int index = listeCalques.getSelectedIndex();
        int destination = index + direction;
        // Les boutons sont normalement désactivés aux bords, mais cette garde sécurise l'appel.
        if (index < 0 || destination < 0 || destination >= calques.size())
            return;

        // La liste et le dessin suivent le même ordre, du fond vers le premier plan.
        // La resynchronisation recrée la liste dans le nouvel ordre métier.
        controleur.changerOrdreCalque(document, index, destination);
        synchroniserCalques();
        listeCalques.setSelectedIndex(destination);
        listeCalques.ensureIndexIsVisible(destination);
        zoneDessin.repaint();
    }

    /** Demande un nom à l'utilisateur pour le calque unique actif. */
    private void demanderNomCalque()
    {
        int index = listeCalques.getSelectedIndex();
        if (index < 0)
            return;
        String nom = JOptionPane.showInputDialog(this, "Nom du calque actif", calques.get(index).getNom());
        if (nom != null && !nom.isBlank())
            renommerCalque(index, nom.strip());
    }

    /** Renomme via MVC puis reconstruit la cellule Swing correspondante. */
    void renommerCalque(int index, String nom)
    {
        controleur.renommerCalque(document, index, nom);
        synchroniserCalques();
        listeCalques.setSelectedIndex(index);
    }

    /** Retire la sélection multiple et choisit un voisin lorsqu'il en reste. */
    private void retirerCalques()
    {
        int[] indices = listeCalques.getSelectedIndices();
        if (indices.length == 0)
            return;
        // Efface d'abord la sélection visuelle pour ne garder aucune référence obsolète.
        listeCalques.clearSelection();
        controleur.retirerCalques(document, indices);
        synchroniserCalques();
        // Sélectionne l'élément qui a pris la place du premier calque supprimé.
        if (!calques.isEmpty())
            listeCalques.setSelectedIndex(Math.min(indices[0], calques.size() - 1));
        zoneDessin.repaint();
        actualiserBoutonsDessin();
    }

    /** Active chaque commande selon le contenu courant du dessin et du document. */
    private void actualiserBoutonsDessin()
    {
        boolean contientTraits = zoneDessin.contientTraits();
        annuler.setEnabled(contientTraits);
        effacer.setEnabled(contientTraits);
        // Un projet peut être enregistré avec des calques, des traits, ou les deux.
        enregistrer.setEnabled(contientTraits || document.getNombreCalques() > 0);
        copierDessin.setEnabled(contientTraits);
        supprimerSelection.setEnabled(zoneDessin.contientSelection());
    }

    /** Demande confirmation avant une suppression irréversible de tous les traits. */
    private void effacerTraits()
    {
        int reponse = JOptionPane.showConfirmDialog(this, "Effacer tous les traits du dessin ?",
                "Effacer les traits", JOptionPane.YES_NO_OPTION);
        if (reponse == JOptionPane.YES_OPTION)
            zoneDessin.effacerTraits();
    }

    /** Choisit un dossier et enregistre le projet multi-calques complet. */
    private void enregistrerDessin()
    {
        JFileChooser destination = new JFileChooser();
        destination.setDialogTitle("Choisir un dossier de destination");
        // Le nom calqueNNN.calque est attribué par FichierCalque.
        destination.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (destination.showDialog(this, "Enregistrer ici") != JFileChooser.APPROVE_OPTION)
            return;

        try {
            // Les dimensions logiques, et non zoomées, sont enregistrées dans le manifeste.
            Dimension taille = zoneDessin.getTailleDessin();
            Path fichier = controleur.enregistrerCalque(document, dessin,
                    taille.width, taille.height, destination.getSelectedFile().toPath());
            JOptionPane.showMessageDialog(this,
                    "Projet de calques enregistré dans " + fichier.toAbsolutePath());
        } catch (IOException | IllegalArgumentException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Enregistrement impossible", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * JList spécialisée qui permet de désélectionner en cliquant dans la
     * zone vide située sous la dernière cellule.
     */
    private static class ListeCalques extends JList<Calque>
    {
        /** Réutilise directement le modèle de liste fourni par le panneau. */
        ListeCalques(DefaultListModel<Calque> calques) { super(calques); }

        /** Intercepte le clic avant que le comportement standard de JList ne s'exécute. */
        @Override
        protected void processMouseEvent(MouseEvent evenement)
        {
            // Seul le début d'un clic gauche doit pouvoir vider la sélection.
            if (evenement.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(evenement)) {
                int index = locationToIndex(evenement.getPoint());
                Rectangle cellule = index < 0 ? null : getCellBounds(index, index);
                // Swing renvoie la cellule la plus proche, y compris sous le dernier calque.
                if (cellule == null || !cellule.contains(evenement.getPoint())) {
                    clearSelection();
                    requestFocusInWindow();
                    // consume empêche JList de resélectionner la cellule la plus proche.
                    evenement.consume();
                    return;
                }
            }
            // Tous les vrais clics de cellule gardent le comportement Swing habituel.
            super.processMouseEvent(evenement);
        }
    }

    /**
     * Objet transférable capable d'exposer soit une image, soit des traits dans
     * leur format vectoriel interne et simultanément sous forme d'image.
     */
    private static class ContenuPressePapiers implements Transferable
    {
        /** Image standard; null lorsque le contenu original est vectoriel. */
        private final BufferedImage image;

        /** Copie vectorielle; null lorsque le contenu original est une image. */
        private final Dessin.CopieTraits traits;

        /** Construit un transfert qui annonce uniquement imageFlavor. */
        ContenuPressePapiers(BufferedImage image)
        {
            this.image = image;
            this.traits = null;
        }

        /** Construit un transfert qui annonce le format vectoriel et une image de secours. */
        ContenuPressePapiers(Dessin.CopieTraits traits)
        {
            this.image = null;
            this.traits = traits;
        }

        /** Liste les formats dans l'ordre de préférence pour le collage. */
        @Override
        public DataFlavor[] getTransferDataFlavors()
        {
            return traits == null ? new DataFlavor[] {DataFlavor.imageFlavor}
                    : new DataFlavor[] {FORMAT_TRAITS, DataFlavor.imageFlavor};
        }

        /** Vérifie si le consommateur peut demander le format indiqué. */
        @Override
        public boolean isDataFlavorSupported(DataFlavor format)
        {
            return DataFlavor.imageFlavor.equals(format) || (traits != null && FORMAT_TRAITS.equals(format));
        }

        /** Fournit les traits originaux ou leur rendu bitmap selon le format demandé. */
        @Override
        public Object getTransferData(DataFlavor format) throws UnsupportedFlavorException
        {
            // Le contrat Transferable impose cette exception pour un format inconnu.
            if (!isDataFlavorSupported(format))
                throw new UnsupportedFlavorException(format);
            if (FORMAT_TRAITS.equals(format))
                return traits;
            // Un consommateur externe reçoit toujours une BufferedImage compatible.
            return traits == null ? image : traits.creerImage();
        }
    }

    /** Valeur de liste regroupant le nom, l'image originale et sa miniature. */
    private static class ImageDisponible
    {
        /** Nom présenté à l'utilisateur et repris lors de la création d'un calque. */
        private final String nom;

        /** Image en pleine résolution utilisée par le futur calque. */
        private final BufferedImage image;

        /** Version réduite calculée une fois pour les affichages successifs. */
        private final ImageIcon miniature;

        /** Prépare immédiatement la miniature lors de l'ajout au catalogue. */
        ImageDisponible(String nom, BufferedImage image)
        {
            this.nom = nom;
            this.image = image;
            miniature = PanneauResultats.creerMiniature(image);
        }
    }

    /** Renderer Swing qui associe miniature et nom dans la liste d'images. */
    private static class RenduImageDisponible extends DefaultListCellRenderer
    {
        /** Conserve les couleurs standard de sélection tout en ajoutant l'icône. */
        @Override
        public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
                boolean selectionne, boolean focus)
        {
            // La liste est typée ImageDisponible; le renderer Swing reçoit toutefois Object.
            ImageDisponible entree = (ImageDisponible) valeur;
            JLabel etiquette = (JLabel) super.getListCellRendererComponent(
                    liste, entree.nom, index, selectionne, focus);
            // Un espacement et une bordure aèrent chaque ligne du catalogue.
            etiquette.setIcon(entree.miniature);
            etiquette.setIconTextGap(10);
            etiquette.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            return etiquette;
        }
    }
}
