package metier;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Modèle d'un document de travail composé de plusieurs calques.
 *
 * Cette classe centralise l'état métier d'un onglet de dessin. Elle est la
 * seule classe autorisée à modifier les instances de {@link Calque}; la vue ne
 * reçoit que des accesseurs en lecture.
 */
public class DocumentCalques
{
    /** Pile ordonnée du fond (indice 0) vers le premier plan. */
    private final ArrayList<Calque> calques = new ArrayList<>();

    private final ArrayList<Calque> selection = new ArrayList<>();
    private final ArrayList<Point> positionsInitiales = new ArrayList<>();
    private Point depart;
    private int minX;
    private int minY;

    /** Retourne le nombre de calques, du fond vers le premier plan. */
    public int getNombreCalques() { return calques.size(); }

    /** Retourne un calque en lecture pour permettre son affichage. */
    public Calque getCalque(int index) { return calques.get(index); }

    /** Retourne une vue non modifiable de la pile de calques. */
    public List<Calque> getCalques() { return Collections.unmodifiableList(calques); }

    /** Ajoute une image au premier plan et retourne le calque créé. */
    public Calque ajouterCalque(String nom, BufferedImage image)
    {
        // Une entité sans image ne pourrait ni être dimensionnée ni être dessinée.
        if (image == null)
            throw new IllegalArgumentException("L'image du calque est absente.");

        // Ajouter en fin de liste place naturellement le nouveau calque au premier plan.
        Calque calque = new Calque(nom, image);
        calques.add(calque);
        return calque;
    }

    /** Renomme le calque désigné. */
    public void renommerCalque(int index, String nom)
    {
        // strip() enlève les espaces accidentels avant le stockage.
        if (nom == null || nom.isBlank())
            throw new IllegalArgumentException("Le nom du calque ne peut pas être vide.");
        calques.get(index).setNom(nom.strip());
    }

    /** Applique une opacité commune aux calques sélectionnés. */
    public void modifierOpacite(int[] indices, int opacite)
    {
        // AlphaComposite attendra ensuite une valeur normalisée entre 0 et 1.
        if (opacite < 0 || opacite > 100)
            throw new IllegalArgumentException("L'opacité doit être comprise entre 0 et 100.");
        // La même commande s'applique à une sélection multiple.
        for (int index : indices)
            calques.get(index).setOpacite(opacite);
    }

    /** Modifie l'échelle d'affichage d'un calque. */
    public void modifierEchelle(int index, int echelle)
    {
        // Une échelle nulle ou négative produirait une image impossible à rendre.
        if (echelle <= 0)
            throw new IllegalArgumentException("L'échelle doit être strictement positive.");
        calques.get(index).setEchelle(echelle);
    }

    /** Affiche ou masque les calques désignés. */
    public void modifierVisibilite(int[] indices, boolean visible)
    {
        // Masquer ne retire jamais l'image du document.
        for (int index : indices)
            calques.get(index).setVisible(visible);
    }

    /** Déplace un calque dans la pile, sans modifier son contenu. */
    public void changerOrdre(int index, int destination)
    {
        // Les deux positions doivent désigner des entrées existantes.
        if (index < 0 || index >= calques.size()
                || destination < 0 || destination >= calques.size())
            throw new IndexOutOfBoundsException("Position de calque invalide.");
        // Un échange suffit car l'interface déplace d'un niveau à la fois.
        Collections.swap(calques, index, destination);
    }

    /** Retire plusieurs calques en traitant les indices du plus grand au plus petit. */
    public void retirerCalques(int[] indices)
    {
        // Retirer un calque sélectionné invaliderait la sélection active.
        selection.clear();
        terminerDeplacement();

        // Une liste d'Integer peut être triée sans modifier le tableau fourni par la vue.
        ArrayList<Integer> ordre = new ArrayList<>();
        for (int index : indices)
            ordre.add(index);
        // Retirer depuis la fin empêche le décalage des indices encore à traiter.
        ordre.sort(Collections.reverseOrder());
        for (int index : ordre)
            calques.remove(index);
    }

    /** Met à jour la sélection métier à partir de la sélection Swing. */
    public void selectionnerCalques(int[] indices)
    {
        // La vue transmet des indices Swing; le métier travaille avec les entités.
        ArrayList<Calque> calquesSelectionnes = new ArrayList<>();
        for (int index : indices)
            calquesSelectionnes.add(calques.get(index));
        this.selection.clear();
        this.selection.addAll(calquesSelectionnes);
        terminerDeplacement();
    }

    /** Indique si un calque fait partie de la sélection active. */
    public boolean estSelectionne(Calque calque)
    {
        return selection.contains(calque);
    }

    /** Applique la pipette à l'unique calque visible sélectionné. */
    public void supprimerCouleurFond(Point point)
    {
        if (selection.size() != 1 || !selection.get(0).estVisible() || selection.get(0).getOpacite() == 0)
            throw new IllegalArgumentException("Sélectionne un seul calque visible pour utiliser la pipette.");

        selection.get(0).supprimerCouleurFond(point.x, point.y);
    }

    /** Lance un déplacement groupé depuis la position de la souris. */
    public void commencerDeplacement(Point souris)
    {
        if (selection.isEmpty())
            return;

        depart = souris;
        positionsInitiales.clear();
        minX = Integer.MAX_VALUE;
        minY = Integer.MAX_VALUE;
        for (Calque calque : selection) {
            positionsInitiales.add(new Point(calque.getX(), calque.getY()));
            minX = Math.min(minX, calque.getX());
            minY = Math.min(minY, calque.getY());
        }
    }

    /** Termine le déplacement groupé courant. */
    public void terminerDeplacement()
    {
        depart = null;
        positionsInitiales.clear();
    }

    /** Indique si un déplacement groupé est en cours. */
    public boolean peutDeplacer()
    {
        return depart != null;
    }

    /** Applique le déplacement courant aux calques sélectionnés. */
    public void deplacer(Point souris)
    {
        if (!peutDeplacer())
            return;

        // Garde un décalage commun tout en empêchant le groupe de sortir en haut ou à gauche.
        int dx = Math.max(-minX, souris.x - depart.x);
        int dy = Math.max(-minY, souris.y - depart.y);
        for (int i = 0; i < selection.size(); i++) {
            Point origine = positionsInitiales.get(i);
            selection.get(i).placer(origine.x + dx, origine.y + dy);
        }
    }

}
