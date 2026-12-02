package vue;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

import controlleur.Controller;
import metier.Calque;
import metier.DocumentCalques;

/** Panneau dédié à la liste et aux propriétés des calques actifs. */
class PanneauGestionCalques extends JPanel
{
    /** Façade MVC par laquelle transitent toutes les commandes utilisateur. */
    private final Controller controleur;

    /** Document métier dont cette vue affiche la pile. */
    private final DocumentCalques document;

    /** Toile à actualiser lorsqu'une propriété modifie le rendu. */
    private final ZoneDessin zoneDessin;

    /** Notifie le panneau parent lorsqu'une suppression modifie les commandes globales. */
    private final Runnable actualiserBoutonsDessin;

    /** Indique au parent que la liste des calques a reçu le focus. */
    private final Runnable listeCalquesFocalisee;

    /** Adaptateur Swing reconstruit à partir du document métier. */
    private final DefaultListModel<Calque> calques = new DefaultListModel<>();

    /** Liste des calques actifs, avec gestion personnalisée des clics hors cellule. */
    private final JList<Calque> listeCalques = new ListeCalques(calques);

    /** Retire tous les calques sélectionnés. */
    private final javax.swing.JButton retirer = new javax.swing.JButton("Retirer");

    /** Ouvre le dialogue de renommage du calque unique sélectionné. */
    private final javax.swing.JButton renommerCalque = new javax.swing.JButton("Renommer");

    /** Monte le calque d'un niveau vers le premier plan. */
    private final javax.swing.JButton monter = new javax.swing.JButton("Monter");

    /** Descend le calque d'un niveau vers le fond. */
    private final javax.swing.JButton descendre = new javax.swing.JButton("Descendre");

    /** État de visibilité appliqué aux calques choisis. */
    private final JCheckBox visible = new JCheckBox("Visible");

    /** Curseur d'opacité exprimé en pourcentage. */
    private final JSlider opacite = new JSlider(0, 100, 50);

    /** Libellé qui affiche une valeur unique ou « Opacités mixtes ». */
    private final JLabel valeurOpacite = new JLabel("Opacité");

    /** Facteur d'échelle du calque unique sélectionné. */
    private final JSpinner echelleCalque = new JSpinner(new SpinnerNumberModel(100, 10, 500, 10));

    /** Empêche les listeners de modifier le métier pendant un rafraîchissement Swing. */
    private boolean miseAJourControles;

    PanneauGestionCalques(Controller controleur, DocumentCalques document, ZoneDessin zoneDessin,
            Runnable actualiserBoutonsDessin, Runnable listeCalquesFocalisee)
    {
        super(new BorderLayout());
        this.controleur = controleur;
        this.document = document;
        this.zoneDessin = zoneDessin;
        this.actualiserBoutonsDessin = actualiserBoutonsDessin;
        this.listeCalquesFocalisee = listeCalquesFocalisee;
        setBorder(BorderFactory.createTitledBorder("Calques actifs"));
        construireControles();
        actualiserCalqueSelectionne();
    }

    /** Retourne le calque unique sélectionné, ou null en cas de sélection multiple. */
    Calque getCalqueSelectionne()
    {
        return listeCalques.getSelectedValuesList().size() == 1 ? listeCalques.getSelectedValue() : null;
    }

    /** Ajoute le calque nouvellement créé et le sélectionne au premier plan. */
    void ajouterCalque(Calque calque)
    {
        synchroniserCalques();
        int dernier = calques.size() - 1;
        listeCalques.setSelectedIndex(dernier);
        listeCalques.ensureIndexIsVisible(dernier);
        zoneDessin.afficherCalque(calque);
        actualiserBoutonsDessin.run();
    }

    /** Construit la liste, les propriétés et les commandes de pile. */
    private void construireControles()
    {
        // La sélection multiple permet d'agir simultanément sur opacité et visibilité.
        listeCalques.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        // Échap dans la liste vide explicitement la sélection de calques.
        listeCalques.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ESCAPE"), "deselectionner");
        listeCalques.getActionMap().put("deselectionner", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evenement) { listeCalques.clearSelection(); }
        });
        listeCalques.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evenement)
            {
                // Une prochaine copie concernera prioritairement un calque actif.
                listeCalquesFocalisee.run();
                zoneDessin.annulerSelection();
            }
        });
        // Attend la fin d'un ajustement Swing pour ne synchroniser qu'une fois le modèle.
        listeCalques.addListSelectionListener(evenement -> {
            if (!evenement.getValueIsAdjusting())
                actualiserCalqueSelectionne();
        });
        add(new JScrollPane(listeCalques), BorderLayout.CENTER);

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
        add(commandes, BorderLayout.SOUTH);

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
        actualiserBoutonsDessin.run();
    }
}