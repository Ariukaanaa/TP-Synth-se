package vue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;

import controlleur.Controller;
import metier.Calque;
import metier.Dessin;
import metier.DocumentCalques;
import metier.Trait;

/** Dessine les calques, les traits et les indications de sélection. */
class RenduZoneDessin
{
    /** Bleu commun au contour des calques et à la sélection des traits. */
    private static final Color COULEUR_SELECTION = new Color(32, 99, 197);

    /** Contrôleur utilisé en lecture pour repérer les calques sélectionnés. */
    private final Controller controleur;

    /** Modèle de la pile d'images affichées sous les traits. */
    private final DocumentCalques document;

    /** Modèle vectoriel des traits dessinés au-dessus des images. */
    private final Dessin dessin;

    RenduZoneDessin(Controller controleur, DocumentCalques document, Dessin dessin)
    {
        this.controleur = controleur;
        this.document = document;
        this.dessin = dessin;
    }

    /** Effectue le rendu complet dans les coordonnées logiques de la toile. */
    void dessiner(Graphics2D contexte, double zoom, boolean traitsVisibles, Point dernierPoint,
            Point apercu, Color couleurStylo, BasicStroke stylo, Rectangle rectangleSelection,
            Rectangle limitesSelection, Rectangle poigneeSelection)
    {
        // Une copie du contexte permet de changer zoom et composite sans affecter Swing.
        Graphics2D graphique = (Graphics2D) contexte.create();
        graphique.scale(zoom, zoom);

        // L'ordre croissant dessine le fond avant les calques du premier plan.
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && calque.getOpacite() > 0) {
                // Convertit l'opacité entière du modèle en alpha entre 0 et 1.
                graphique.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, calque.getOpacite() / 100f));
                graphique.drawImage(calque.getImage(), calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee(), null);
            }
        }
        // Le halo est dessiné après les images pour rester visible.
        dessinerHaloCalques(graphique, zoom);
        if (traitsVisibles) {
            dessinerTraits(graphique);
            // L'aperçu de ligne n'est pas encore stocké dans le modèle.
            if (dernierPoint != null && apercu != null) {
                graphique.setColor(couleurStylo);
                graphique.setStroke(stylo);
                graphique.draw(new Line2D.Double(dernierPoint, apercu));
            }
            dessinerSelection(graphique, zoom, rectangleSelection, limitesSelection, poigneeSelection);
        }
        // Toute copie de Graphics doit être libérée après le rendu.
        graphique.dispose();
    }

    /** Entoure les calques sélectionnés avec un halo bleu indépendant du zoom. */
    private void dessinerHaloCalques(Graphics2D graphique, double zoom)
    {
        graphique.setComposite(AlphaComposite.SrcOver);
        graphique.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);
            if (calque.estVisible() && controleur.estCalqueSelectionne(document, calque)) {
                Rectangle contour = new Rectangle(calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee());
                // Plusieurs contours translucides de largeurs décroissantes créent le halo.
                for (int largeur = 10; largeur >= 4; largeur -= 2) {
                    graphique.setColor(new Color(35, 125, 245, 35));
                    graphique.setStroke(new BasicStroke((float) (largeur / zoom)));
                    graphique.draw(contour);
                }
                // Le dernier contour opaque délimite précisément le calque.
                graphique.setColor(COULEUR_SELECTION);
                graphique.setStroke(new BasicStroke((float) (1 / zoom)));
                graphique.draw(contour);
            }
        }
    }

    /** Dessine les copies en lecture des traits fournies par le modèle. */
    private void dessinerTraits(Graphics2D graphique)
    {
        graphique.setComposite(AlphaComposite.SrcOver);
        // L'anticrénelage adoucit les bords des formes vectorielles.
        graphique.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Trait trait : dessin.getTraits()) {
            graphique.setColor(trait.getCouleur());
            graphique.fill(trait.getForme());
        }
    }

    /** Dessine la zone temporaire ou les limites finales avec une bordure pointillée. */
    private void dessinerSelection(Graphics2D graphique, double zoom, Rectangle rectangleSelection,
            Rectangle limitesSelection, Rectangle poigneeSelection)
    {
        // Pendant un glisser, le rectangle temporaire remplace les limites du modèle.
        Rectangle limites = rectangleSelection != null ? rectangleSelection : limitesSelection;
        if (limites == null)
            return;
        graphique.setColor(COULEUR_SELECTION);
        // La largeur et les tirets sont compensés pour garder le même aspect à tout zoom.
        float largeur = (float) (1 / zoom);
        graphique.setStroke(new BasicStroke(largeur, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10, new float[] {4 * largeur}, 0));
        graphique.draw(limites);
        // La poignée n'apparaît qu'une fois la sélection terminée.
        if (rectangleSelection == null && poigneeSelection != null)
            graphique.fill(poigneeSelection);
    }
}