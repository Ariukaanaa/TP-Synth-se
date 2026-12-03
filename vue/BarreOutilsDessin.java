package vue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** Barre des outils de dessin, indépendante de la gestion des calques. */
class BarreOutilsDessin extends JPanel
{
    /** Copie tous les traits, indépendamment de la sélection courante. */
    private final JButton copierDessin = new JButton("Copier le dessin");

    /** Supprime uniquement les traits actuellement sélectionnés. */
    private final JButton supprimerSelection = new JButton("Supprimer");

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

    /** Couleur choisie pour les prochains traits et pour l'échantillon. */
    private Color couleurStylo = Color.BLACK;

    /** Assemble les outils et transmet les actions qui appartiennent au panneau. */
    BarreOutilsDessin(ZoneDessin zoneDessin, Runnable copier, Runnable copierTout,
            Runnable coller, IntConsumer changerZoom)
    {
        super(new GridLayout(3, 1));
        JPanel modes = creerModes(zoneDessin);
        add(modes);
        add(creerReglagesStylo(zoneDessin));
        add(creerCommandes(zoneDessin, copier, copierTout, coller, changerZoom, modes));

        supprimerSelection.setToolTipText("Supprimer les traits sélectionnés (Suppr)");
        supprimerSelection.addActionListener(evenement -> zoneDessin.supprimerSelection());
    }

    /** Active les outils compatibles après le collage de formes vectorielles. */
    void preparerCollageTraits()
    {
        selection.setSelected(true);
        afficherTraits.setSelected(true);
        reglageGomme.setVisible(false);
    }

    /** Synchronise les commandes dépendant du contenu et de la sélection. */
    void actualiserEtatDessin(boolean contientTraits, boolean contientSelection)
    {
        copierDessin.setEnabled(contientTraits);
        supprimerSelection.setEnabled(contientSelection);
    }

    /** Met à jour l'affichage du zoom et désactive les limites atteintes. */
    void actualiserZoom(int zoom)
    {
        niveauZoom.setText(zoom + " %");
        zoomArriere.setEnabled(zoom > 25);
        zoomAvant.setEnabled(zoom < 300);
    }

    /** Crée les boutons radio mutuellement exclusifs qui pilotent la souris. */
    private JPanel creerModes(ZoneDessin zoneDessin)
    {
        // Le mode dessin est actif au démarrage pour permettre un tracé immédiat.
        JRadioButton dessin = new JRadioButton("Dessin", true);
        JRadioButton deplacement = new JRadioButton("Déplacer");
        JRadioButton gomme = new JRadioButton("Gomme");
        gomme.setToolTipText("Clique ou fais glisser pour effacer une partie des traits.");
        JRadioButton pipette = new JRadioButton("Pipette");
        pipette.setToolTipText("Sélectionne un calque visible, puis clique sur sa couleur de fond.");
        // ButtonGroup garantit qu'un seul outil reste sélectionné à la fois.
        ButtonGroup modes = new ButtonGroup();
        modes.add(dessin);
        modes.add(deplacement);
        modes.add(gomme);
        modes.add(selection);
        modes.add(pipette);
        selection.setToolTipText("Clique sur un trait ou trace un rectangle. Fais glisser la sélection pour la déplacer.");
        // Chaque bouton transmet simplement le nouveau mode à ZoneDessin.
        dessin.addActionListener(evenement -> changerMode(zoneDessin, ModeDessin.DESSIN));
        deplacement.addActionListener(evenement -> changerMode(zoneDessin, ModeDessin.DEPLACEMENT));
        gomme.addActionListener(evenement -> changerMode(zoneDessin, ModeDessin.GOMME));
        selection.addActionListener(evenement -> changerMode(zoneDessin, ModeDessin.SELECTION));
        pipette.addActionListener(evenement -> changerMode(zoneDessin, ModeDessin.PIPETTE));

        // FlowLayout conserve une barre compacte alignée à gauche.
        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panneau.add(dessin);
        panneau.add(deplacement);
        panneau.add(gomme);
        panneau.add(selection);
        panneau.add(pipette);
        return panneau;
    }

    /** Crée les contrôles de couleur, largeur, visibilité et suppression. */
    private JPanel creerReglagesStylo(ZoneDessin zoneDessin)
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
        panneau.add(supprimerSelection);
        return panneau;
    }

    /** Crée les commandes de presse-papiers et de zoom. */
    private JPanel creerCommandes(ZoneDessin zoneDessin, Runnable copier, Runnable copierTout,
            Runnable coller, IntConsumer changerZoom, JPanel modes)
    {
        JPanel outils = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton boutonCopier = new JButton("Copier");
        boutonCopier.addActionListener(evenement -> copier.run());
        copierDessin.addActionListener(evenement -> copierTout.run());
        JButton boutonColler = new JButton("Coller");
        boutonColler.addActionListener(evenement -> coller.run());
        outils.add(boutonCopier);
        outils.add(copierDessin);
        outils.add(boutonColler);

        // Commandes de zoom centrées sur la partie visible de la toile.
        zoomArriere.setToolTipText("Dézoomer");
        zoomAvant.setToolTipText("Zoomer");
        zoomArriere.addActionListener(evenement -> changerZoom.accept(-25));
        zoomAvant.addActionListener(evenement -> changerZoom.accept(25));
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
        return outils;
    }

    /** Applique le mode et affiche son éventuel réglage contextuel. */
    private void changerMode(ZoneDessin zoneDessin, ModeDessin mode)
    {
        zoneDessin.changerMode(mode);
        reglageGomme.setVisible(mode == ModeDessin.GOMME);
    }
}
