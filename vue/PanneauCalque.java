package vue;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Point;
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

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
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
import javax.swing.JSplitPane;
import javax.swing.JSpinner;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import controlleur.Controller;
import metier.Calque;
import metier.CopieTraits;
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

    /** Ajoute l'image du catalogue sélectionnée à la pile active. */
    private final JButton ajouterCalque = new JButton("Ajouter au calque");

    /** Retire la dernière forme vectorielle ajoutée. */
    private final JButton annuler = new JButton("Annuler le dernier trait");

    /** Efface l'ensemble des traits après confirmation. */
    private final JButton effacer = new JButton("Effacer les traits");

    /** Enregistre la pile, ses propriétés et le dessin dans un fichier CALQUE. */
    private final JButton enregistrer = new JButton("Enregistrer les calques");

    /** Toile chargée du rendu et des interactions de souris. */
    private final ZoneDessin zoneDessin;

    /** Conteneur défilable de la toile, également responsable du Ctrl+molette. */
    private final JScrollPane defilementDessin;

    /** Zoom entier compris entre 25 et 300. */
    private int zoom = 100;

    /** Départage la liste d'images et la liste de calques lors d'une copie. */
    private boolean copierDepuisImages;

    /** Barre autonome qui regroupe les outils de dessin et leurs réglages. */
    private final BarreOutilsDessin barreOutils;

    /** Liste et commandes qui modifient la pile de calques active. */
    private final PanneauGestionCalques panneauCalques;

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
        panneauCalques = new PanneauGestionCalques(controleur, document, zoneDessin,
            this::actualiserBoutonsDessin, () -> copierDepuisImages = false);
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
        barreOutils = new BarreOutilsDessin(zoneDessin, () -> copier(false), () -> copier(true),
            this::coller, this::changerZoom);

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
        listes.add(panneauCalques);
        colonne.add(listes, BorderLayout.CENTER);
        colonne.add(commandesDessin, BorderLayout.SOUTH);
        // Une largeur stable empêche les listes d'écraser la toile.
        colonne.setPreferredSize(new Dimension(300, 600));
        colonne.setMinimumSize(new Dimension(280, 320));

        // Le séparateur permet à l'utilisateur de choisir la place accordée aux listes.
        JSplitPane contenu = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, toile, colonne);
        contenu.setResizeWeight(1);
        add(barreOutils, BorderLayout.NORTH);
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
        actualiserBoutonsDessin();
    }

    /** Fabrique un nouvel onglet vide qui partage seulement les images disponibles. */
    PanneauCalque nouveauPanneau()
    {
        return new PanneauCalque(controleur, images);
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
        barreOutils.actualiserZoom(zoom);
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
        Calque calque = panneauCalques.getCalqueSelectionne();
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
        if (transfert != null && transfert.isDataFlavorSupported(ContenuPressePapiers.FORMAT_TRAITS)) {
            CopieTraits copie = (CopieTraits) transfert.getTransferData(ContenuPressePapiers.FORMAT_TRAITS);
            // Le collage bascule automatiquement dans le mode le plus adapté.
            barreOutils.preparerCollageTraits();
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
        panneauCalques.ajouterCalque(calque);
        // La toile adapte ses dimensions et les boutons sont recalculés.
        zoneDessin.afficherCalque(calque);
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
        barreOutils.actualiserEtatDessin(contientTraits, zoneDessin.contientSelection());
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

}
