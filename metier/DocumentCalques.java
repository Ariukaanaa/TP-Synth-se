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
    private final ArrayList<Calque> calques = new ArrayList<>();
    private final GestionCalques gestionSelection = new GestionCalques();

    /** Retourne le nombre de calques, du fond vers le premier plan. */
    public int getNombreCalques() { return calques.size(); }

    /** Retourne un calque en lecture pour permettre son affichage. */
    public Calque getCalque(int index) { return calques.get(index); }

    /** Retourne une vue non modifiable de la pile de calques. */
    public List<Calque> getCalques() { return Collections.unmodifiableList(calques); }

    /** Ajoute une image au premier plan et retourne le calque créé. */
    public Calque ajouterCalque(String nom, BufferedImage image)
    {
        if (image == null)
            throw new IllegalArgumentException("L'image du calque est absente.");
        Calque calque = new Calque(nom, image);
        calques.add(calque);
        return calque;
    }

    /** Renomme le calque désigné. */
    public void renommerCalque(int index, String nom)
    {
        if (nom == null || nom.isBlank())
            throw new IllegalArgumentException("Le nom du calque ne peut pas être vide.");
        calques.get(index).setNom(nom.strip());
    }

    /** Applique une opacité commune aux calques sélectionnés. */
    public void modifierOpacite(int[] indices, int opacite)
    {
        if (opacite < 0 || opacite > 100)
            throw new IllegalArgumentException("L'opacité doit être comprise entre 0 et 100.");
        for (int index : indices)
            calques.get(index).setOpacite(opacite);
    }

    /** Modifie l'échelle d'affichage d'un calque. */
    public void modifierEchelle(int index, int echelle)
    {
        if (echelle <= 0)
            throw new IllegalArgumentException("L'échelle doit être strictement positive.");
        calques.get(index).setEchelle(echelle);
    }

    /** Affiche ou masque les calques désignés. */
    public void modifierVisibilite(int[] indices, boolean visible)
    {
        for (int index : indices)
            calques.get(index).setVisible(visible);
    }

    /** Déplace un calque dans la pile, sans modifier son contenu. */
    public void changerOrdre(int index, int destination)
    {
        if (index < 0 || index >= calques.size()
                || destination < 0 || destination >= calques.size())
            throw new IndexOutOfBoundsException("Position de calque invalide.");
        Collections.swap(calques, index, destination);
    }

    /** Retire plusieurs calques en traitant les indices du plus grand au plus petit. */
    public void retirerCalques(int[] indices)
    {
        gestionSelection.selectionner(List.of());
        ArrayList<Integer> ordre = new ArrayList<>();
        for (int index : indices)
            ordre.add(index);
        ordre.sort(Collections.reverseOrder());
        for (int index : ordre)
            calques.remove(index);
    }

    /** Met à jour la sélection métier à partir de la sélection Swing. */
    public void selectionnerCalques(int[] indices)
    {
        ArrayList<Calque> selection = new ArrayList<>();
        for (int index : indices)
            selection.add(calques.get(index));
        gestionSelection.selectionner(selection);
    }

    /** Indique si un calque fait partie de la sélection active. */
    public boolean estSelectionne(Calque calque)
    {
        return gestionSelection.estSelectionne(calque);
    }

    /** Lance un déplacement groupé depuis la position de la souris. */
    public void commencerDeplacement(Point souris)
    {
        gestionSelection.commencerDeplacement(souris);
    }

    /** Termine le déplacement groupé courant. */
    public void terminerDeplacement()
    {
        gestionSelection.terminerDeplacement();
    }

    /** Indique si un déplacement groupé est en cours. */
    public boolean peutDeplacer()
    {
        return gestionSelection.peutDeplacer();
    }

    /** Applique le déplacement courant aux calques sélectionnés. */
    public void deplacer(Point souris)
    {
        gestionSelection.deplacer(souris);
    }

}
