package metier;

import java.awt.Point;
import javax.swing.ListModel;

public class GestionCalques
{
    private final ListModel<Calque> calques;
    private Calque selection;
    private Point decalageSouris;

    public GestionCalques(ListModel<Calque> calques)
    {
        this.calques = calques;
    }

    public void selectionner(Calque calque)
    {
        this.selection = calque;
        this.decalageSouris = null;
    }

    public Calque getSelection()
    {
        return selection;
    }

    public void commencerDeplacement(Point souris)
    {
        if (selection == null)
            return;

        decalageSouris = new Point(
                souris.x - selection.getX(),
                souris.y - selection.getY());
    }

    public void terminerDeplacement()
    {
        decalageSouris = null;
    }

    public boolean peutDeplacer()
    {
        return selection != null && decalageSouris != null;
    }

    public void deplacer(Point souris)
    {
        if (!peutDeplacer())
            return;

        int x = Math.max(0, souris.x - decalageSouris.x);
        int y = Math.max(0, souris.y - decalageSouris.y);

        selection.placer(x, y);
    }
}