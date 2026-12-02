package metier;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * Service interne qui gère la sélection et le déplacement groupé.
 * Il n'est exposé ni au contrôleur ni à la vue : {@link DocumentCalques}
 * constitue la façade du modèle.
 */
class GestionCalques
{
    /** Références vers les calques actuellement sélectionnés. */
    private final ArrayList<Calque> selection = new ArrayList<>();

    /** Position de chaque calque au commencement d'un glisser. */
    private final ArrayList<Point> positionsInitiales = new ArrayList<>();

    /** Coordonnée de la souris au début du déplacement groupé. */
    private Point depart;

    /** Plus petite abscisse initiale, utilisée pour bloquer le bord gauche. */
    private int minX;

    /** Plus petite ordonnée initiale, utilisée pour bloquer le bord supérieur. */
    private int minY;

    /** Remplace la sélection active et annule tout déplacement incomplet. */
    public void selectionner(List<Calque> calques)
    {
        selection.clear();
        selection.addAll(calques);
        terminerDeplacement();
    }

    /** Indique au rendu s'il doit afficher le halo de sélection sur un calque. */
    public boolean estSelectionne(Calque calque)
    {
        return selection.contains(calque);
    }

    /** Mémorise le point de départ et les positions de tous les calques choisis. */
    public void commencerDeplacement(Point souris)
    {
        // Sans sélection, un glisser sur la toile ne doit rien modifier.
        if (selection.isEmpty())
            return;

        depart = souris;
        positionsInitiales.clear();

        // Ces valeurs extrêmes seront remplacées par la première position rencontrée.
        minX = Integer.MAX_VALUE;
        minY = Integer.MAX_VALUE;
        for (Calque calque : selection) {
            // Une copie du Point empêche les aperçus successifs de cumuler les erreurs.
            positionsInitiales.add(new Point(calque.getX(), calque.getY()));
            minX = Math.min(minX, calque.getX());
            minY = Math.min(minY, calque.getY());
        }
    }

    /** Efface l'état temporaire du glisser sans toucher à la sélection. */
    public void terminerDeplacement()
    {
        depart = null;
        positionsInitiales.clear();
    }

    /** Un déplacement est actif uniquement si un point de départ existe. */
    public boolean peutDeplacer()
    {
        return depart != null;
    }

    /** Repositionne tout le groupe avec un décalage commun. */
    public void deplacer(Point souris)
    {
        if (!peutDeplacer())
            return;

        // Le même déplacement s’applique à tous les calques, même si l’un atteint le bord.
        // Le maximum interdit au calque le plus à gauche/haut de sortir de la toile.
        int dx = Math.max(-minX, souris.x - depart.x);
        int dy = Math.max(-minY, souris.y - depart.y);
        for (int i = 0; i < selection.size(); i++) {
            // L'indice associe chaque calque à sa position mémorisée.
            Point origine = positionsInitiales.get(i);
            selection.get(i).placer(origine.x + dx, origine.y + dy);
        }
    }
}
