package vue;

import java.awt.Cursor;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import metier.Calque;

/** Traduit les événements souris en commandes selon l'outil actif. */
class GestionSouris extends MouseAdapter
{
    /** Toile dont les interactions sont gérées. */
    private final ZoneDessin zone;

    GestionSouris(ZoneDessin zone) { this.zone = zone; }

    @Override
    public void mousePressed(MouseEvent evenement)
    {
        // Donne le focus à la toile pour que les raccourcis clavier restent disponibles.
        zone.requestFocusInWindow();
        if (!SwingUtilities.isLeftMouseButton(evenement))
            return;
        // Chaque mode initialise un type de geste différent.
        if (zone.mode == ModeDessin.DEPLACEMENT)
            zone.controleur.commencerDeplacementCalques(zone.document, zone.positionDessin(evenement));
        else if (zone.mode == ModeDessin.GOMME && zone.traitsVisibles)
            zone.gommer(zone.positionDessin(evenement));
        else if (zone.mode == ModeDessin.SELECTION && zone.traitsVisibles)
            zone.commencerSelection(zone.positionDessin(evenement), evenement.isControlDown());
    }

    @Override
    public void mouseReleased(MouseEvent evenement)
    {
        if (SwingUtilities.isLeftMouseButton(evenement)) {
            // Traite une dernière portion de gomme jusqu'au point exact de relâchement.
            if (zone.dernierPointGomme != null && !zone.dernierPointGomme.equals(zone.positionDessin(evenement)))
                zone.gommer(zone.positionDessin(evenement));
            zone.dernierPointGomme = null;
            // Tous les déplacements, calques ou traits, se terminent ici.
            zone.controleur.terminerDeplacementCalques(zone.document);
                if (zone.gestionSelection.gesteEnCours())
                zone.finaliserSelection(zone.positionDessin(evenement));
        }
    }

    @Override
    public void mouseClicked(MouseEvent evenement)
    {
        // Le clic droit est un raccourci naturel pour terminer une ligne en cours.
        if (SwingUtilities.isRightMouseButton(evenement))
            zone.terminerTrace();
        else if (zone.mode == ModeDessin.DESSIN && zone.traitsVisibles
                && SwingUtilities.isLeftMouseButton(evenement))
            zone.tracer(zone.positionDessin(evenement));
        else if (zone.mode == ModeDessin.PIPETTE && SwingUtilities.isLeftMouseButton(evenement))
            preleverCouleur(evenement);
    }

    /** Convertit le clic en pixel de la toile et applique la pipette via le contrôleur. */
    private void preleverCouleur(MouseEvent evenement)
    {
        double zoom = zone.getZoom();
        // La partie entière désigne le pixel visé, même si le zoom l'affiche sur plusieurs pixels.
        Point point = new Point((int) Math.floor(evenement.getX() / zoom),
                (int) Math.floor(evenement.getY() / zoom));
        try {
            zone.controleur.supprimerCouleurFond(zone.document, point);
            zone.repaint();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(zone, e.getMessage(), "Pipette", JOptionPane.WARNING_MESSAGE);
        }
    }

    @Override
    public void mouseMoved(MouseEvent evenement)
    {
        // En mode dessin, la souris montre le prochain segment sans l'enregistrer.
        if (zone.dernierPoint != null) {
            zone.apercu = zone.positionDessin(evenement);
            zone.repaint();
        }
        // Le curseur indique visuellement quand la poignée peut être saisie.
        if (zone.mode == ModeDessin.SELECTION) {
                boolean surPoignee = zone.gestionSelection.estSurPoignee(zone.positionDessin(evenement));
            zone.setCursor(Cursor.getPredefinedCursor(surPoignee
                    ? Cursor.SE_RESIZE_CURSOR : Cursor.CROSSHAIR_CURSOR));
        }
    }

    @Override
    public void mouseExited(MouseEvent evenement)
    {
        // Aucun aperçu ne doit rester affiché hors de la toile.
        zone.apercu = null;
        zone.repaint();
    }

    @Override
    public void mouseDragged(MouseEvent evenement)
    {
        // La priorité suit le geste qui a effectivement commencé.
        if (zone.dernierPointGomme != null)
            zone.gommer(zone.positionDessin(evenement));
            else if (zone.gestionSelection.gesteEnCours()) {
            zone.glisserSelection(zone.positionDessin(evenement));
            // Garde le pointeur visible lorsque le geste atteint le bord du JScrollPane.
            zone.defilerVers(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
        }
        else if (zone.controleur.peutDeplacerCalques(zone.document)) {
            // Le contrôleur applique le déplacement commun à tous les calques choisis.
            zone.controleur.deplacerCalques(zone.document, zone.positionDessin(evenement));

            // Recherche l'extrémité la plus lointaine afin d'agrandir la toile si besoin.
            int largeur = 0;
            int hauteur = 0;
            for (int i = 0; i < zone.document.getNombreCalques(); i++) {
                Calque calque = zone.document.getCalque(i);
                if (zone.controleur.estCalqueSelectionne(zone.document, calque)) {
                    largeur = Math.max(largeur, calque.getX() + calque.getLargeurAffichee());
                    hauteur = Math.max(hauteur, calque.getY() + calque.getHauteurAffichee());
                }
            }
            zone.agrandir(largeur, hauteur);
            zone.repaint();
            zone.defilerVers(new Rectangle(evenement.getX(), evenement.getY(), 1, 1));
        }
    }
}
