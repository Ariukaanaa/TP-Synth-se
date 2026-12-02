package metier;

import java.awt.image.BufferedImage;

/**
 * Entité métier représentant une image positionnée dans un document.
 *
 * Les mutateurs ont une visibilité de paquet afin que seule la couche métier
 * puisse changer l'état d'un calque.
 */
public class Calque
{
    /** Nom lisible affiché dans la liste des calques et enregistré dans le projet. */
    private String nom;

    /** Pixels originaux du calque; le placement et l'échelle sont stockés à part. */
    private final BufferedImage image;

    /** Position horizontale du coin supérieur gauche sur la toile. */
    private int x;

    /** Position verticale du coin supérieur gauche sur la toile. */
    private int y;

    /** Pourcentage d'opacité, initialisé à 50 % pour distinguer les superpositions. */
    private int opacite = 50;

    /** Pourcentage de mise à l'échelle; 100 signifie la taille d'origine. */
    private int echelle = 100;

    /** Un calque masqué reste dans le document mais n'est pas dessiné. */
    private boolean visible = true;

    /**
     * Constructeur volontairement limité au paquet {@code metier}.
     * Les vues doivent demander la création au contrôleur.
     */
    Calque(String nom, BufferedImage image)
    {
        this.nom = nom;
        this.image = image;
    }

    /** Retourne le nom affiché dans la liste des calques. */
    public String getNom() { return nom; }
    /** Retourne l'image du calque. */
    public BufferedImage getImage() { return image; }
    /** Retourne l'abscisse du calque dans la toile. */
    public int getX() { return x; }
    /** Retourne l'ordonnée du calque dans la toile. */
    public int getY() { return y; }
    /** Retourne l'opacité comprise entre 0 et 100. */
    public int getOpacite() { return opacite; }
    /** Retourne l'échelle d'affichage en pourcentage. */
    public int getEchelle() { return echelle; }
    /** Indique si le calque participe au rendu. */
    public boolean estVisible() { return visible; }

    /** Calcule la largeur affichée après application de l'échelle. */
    public int getLargeurAffichee()
    {
        // Math.max garantit une dimension valide même avec une image très petite.
        return Math.max(1, (int) Math.round(image.getWidth() * (echelle / 100.0)));
    }

    /** Calcule la hauteur affichée après application de l'échelle. */
    public int getHauteurAffichee()
    {
        return Math.max(1, (int) Math.round(image.getHeight() * (echelle / 100.0)));
    }

    /** Change la position; seul le service de gestion du modèle peut l'appeler. */
    void placer(int x, int y)
    {
        this.x = x;
        this.y = y;
    }

    /** Mutateur interne utilisé après validation par {@link DocumentCalques}. */
    void setNom(String nom) { this.nom = nom; }
    /** Mutateur interne utilisé après validation par {@link DocumentCalques}. */
    void setOpacite(int opacite) { this.opacite = opacite; }
    /** Mutateur interne utilisé après validation par {@link DocumentCalques}. */
    void setEchelle(int echelle) { this.echelle = echelle; }
    /** Mutateur interne utilisé par {@link DocumentCalques}. */
    void setVisible(boolean visible) { this.visible = visible; }

    /** Affiche naturellement le nom du calque dans les composants Swing. */
    @Override
    public String toString() { return nom; }
}
