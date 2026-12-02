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
    private final ArrayList<Calque> selection = new ArrayList<>();
    private final ArrayList<Point> positionsInitiales = new ArrayList<>();
    private Point depart;
    private int minX;
    private int minY;

    public void selectionner(List<Calque> calques)
    {
        selection.clear();
        selection.addAll(calques);
        terminerDeplacement();
    }

    public boolean estSelectionne(Calque calque)
    {
        return selection.contains(calque);
    }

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

    public void terminerDeplacement()
    {
        depart = null;
        positionsInitiales.clear();
    }

    public boolean peutDeplacer()
    {
        return depart != null;
    }

    public void deplacer(Point souris)
    {
        if (!peutDeplacer())
            return;

        // Le même déplacement s’applique à tous les calques, même si l’un atteint le bord.
        int dx = Math.max(-minX, souris.x - depart.x);
        int dy = Math.max(-minY, souris.y - depart.y);
        for (int i = 0; i < selection.size(); i++) {
            Point origine = positionsInitiales.get(i);
            selection.get(i).placer(origine.x + dx, origine.y + dy);
        }
    }
}
