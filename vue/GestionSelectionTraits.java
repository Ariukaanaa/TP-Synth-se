package vue;

import java.awt.Point;
import java.awt.Rectangle;

import controlleur.Controller;
import metier.Dessin;

/** Gère les gestes, les limites et l'aperçu de la sélection vectorielle. */
class GestionSelectionTraits
{
    /** Taille visuelle de la poignée de redimensionnement, avant correction du zoom. */
    private static final int TAILLE_POIGNEE = 8;

    /** Toile dont les limites et le rendu sont actualisés. */
    private final ZoneDessin zone;

    /** Toutes les mutations métier passent par cette façade MVC. */
    private final Controller controleur;

    /** Modèle vectoriel des traits dessinés au-dessus des images. */
    private final Dessin dessin;

    /** Notification vers PanneauCalque pour actualiser l'état de ses boutons. */
    private final Runnable traitsModifies;

    /** Origine d'un rectangle de sélection en cours. */
    private Point departSelection;

    /** Position précédente pendant le déplacement d'une sélection. */
    private Point departDeplacement;

    /** Point initial de la poignée pendant un redimensionnement. */
    private Point departRedimensionnement;

    /** Rectangle temporaire dessiné pendant une sélection par zone. */
    private Rectangle rectangleSelection;

    /** Limites synchronisées avec la sélection stockée dans le métier. */
    private Rectangle limitesSelection;

    GestionSelectionTraits(ZoneDessin zone, Controller controleur, Dessin dessin, Runnable traitsModifies)
    {
        this.zone = zone;
        this.controleur = controleur;
        this.dessin = dessin;
        this.traitsModifies = traitsModifies;
    }

    /** Vide la sélection métier et tout l'état visuel du geste. */
    void annulerSelection()
    {
        controleur.annulerSelectionTraits(dessin);
        limitesSelection = null;
        terminerGesteSelection();
        traitsModifies.run();
        zone.repaint();
    }

    /** Efface uniquement les variables temporaires d'un geste de souris. */
    void terminerGesteSelection()
    {
        departSelection = null;
        departDeplacement = null;
        departRedimensionnement = null;
        controleur.terminerTransformationTraits(dessin);
        rectangleSelection = null;
    }

    /** Indique si l'un des trois gestes possibles de sélection est actif. */
    boolean gesteEnCours()
    {
        return departSelection != null || departDeplacement != null || departRedimensionnement != null;
    }

    /** Calcule la poignée du coin inférieur droit avec une taille visuelle constante. */
    Rectangle getPoignee()
    {
        if (limitesSelection == null)
            return null;
        // Diviser par le zoom compense l'échelle appliquée au Graphics2D.
        int taille = Math.max(2, (int) Math.round(TAILLE_POIGNEE / zone.getZoom()));
        return new Rectangle(limitesSelection.x + limitesSelection.width - taille / 2,
                limitesSelection.y + limitesSelection.height - taille / 2, taille, taille);
    }

    boolean estSurPoignee(Point point)
    {
        Rectangle poignee = getPoignee();
        return poignee != null && poignee.contains(point);
    }

    Rectangle getLimites()
    {
        return limitesSelection == null ? null : new Rectangle(limitesSelection);
    }

    Rectangle getRectangleApercu()
    {
        return rectangleSelection == null ? null : new Rectangle(rectangleSelection);
    }

    void setLimites(Rectangle limites)
    {
        limitesSelection = limites == null ? null : new Rectangle(limites);
    }

    /** Choisit entre ajout, redimensionnement, déplacement ou nouvelle sélection. */
    void commencer(Point point, boolean additionnelle)
    {
        // Ctrl force la création d'une zone ajoutée à la sélection existante.
        if (additionnelle) {
            departSelection = point;
        // La poignée a priorité sur l'intérieur de la sélection.
        } else if (estSurPoignee(point)) {
            departRedimensionnement = point;
            controleur.commencerRedimensionnementTraits(dessin);
        // Cliquer dans le rectangle prépare un déplacement des formes choisies.
        } else if (limitesSelection != null && limitesSelection.contains(point)) {
            departDeplacement = point;
        // Cliquer ailleurs efface l'ancienne sélection et commence un nouveau rectangle.
        } else {
            annulerSelection();
            departSelection = point;
        }
    }

    /** Demande au modèle un redimensionnement depuis les formes initiales. */
    private void redimensionnerSelection(Point point)
    {
        limitesSelection = controleur.redimensionnerTraits(dessin, departRedimensionnement, point);
        if (limitesSelection != null)
            zone.agrandir(limitesSelection.x + limitesSelection.width + 1,
                    limitesSelection.y + limitesSelection.height + 1);
        zone.repaint();
    }

    /** Met à jour le geste de sélection correspondant à l'état courant. */
    void glisser(Point point)
    {
        if (departRedimensionnement != null) {
            redimensionnerSelection(point);
        } else if (departSelection != null) {
            // Pendant une sélection par zone, seul le rectangle d'aperçu est modifié.
            rectangleSelection = new Rectangle(departSelection);
            rectangleSelection.add(point);
            zone.repaint();
        } else if (departDeplacement != null) {
            // Le modèle applique une translation incrémentale depuis la position précédente.
            int dx = point.x - departDeplacement.x;
            int dy = point.y - departDeplacement.y;
            if (dx != 0 || dy != 0) {
                limitesSelection = controleur.deplacerTraits(dessin, dx, dy);
                if (limitesSelection != null)
                    zone.agrandir(limitesSelection.x + limitesSelection.width + 1,
                            limitesSelection.y + limitesSelection.height + 1);
                zone.repaint();
            }
            // La position courante devient la référence du prochain mouseDragged.
            departDeplacement = point;
        }
    }

    /** Termine le geste, met à jour la sélection métier puis repeint la toile. */
    void finaliser(Point point)
    {
        glisser(point);
        if (departSelection != null) {
            // Un clic sélectionne le trait le plus haut sous la souris.
            // Un glisser utilise la zone; un clic utilise un petit rayon de tolérance.
            if (point.equals(departSelection))
                controleur.selectionnerTrait(dessin, point, 3 / zone.getZoom());
            else
                controleur.selectionnerTraits(dessin, rectangleSelection);
            limitesSelection = dessin.getLimitesSelection();
        }
        terminerGesteSelection();
        traitsModifies.run();
        zone.repaint();
    }

    /** Fait défiler la toile jusqu'au rectangle de la sélection. */
    void montrerSelection()
    {
        if (limitesSelection != null) {
            // Les limites logiques sont multipliées par le zoom pour devenir des pixels Swing.
            double zoom = zone.getZoom();
            zone.defilerVers(new Rectangle((int) Math.floor(limitesSelection.x * zoom),
                    (int) Math.floor(limitesSelection.y * zoom),
                    (int) Math.ceil(limitesSelection.width * zoom),
                    (int) Math.ceil(limitesSelection.height * zoom)));
        }
    }
}