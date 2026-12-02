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
    private String nom;
    private final BufferedImage image;
    private int x;
    private int y;
    private int opacite = 50;
    private int echelle = 100;
    private boolean visible = true;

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
        return Math.max(1, (int) Math.round(image.getWidth() * (echelle / 100.0)));
    }

    /** Calcule la hauteur affichée après application de l'échelle. */
    public int getHauteurAffichee()
    {
        return Math.max(1, (int) Math.round(image.getHeight() * (echelle / 100.0)));
    }

    void placer(int x, int y)
    {
        this.x = x;
        this.y = y;
    }

    void setNom(String nom) { this.nom = nom; }
    void setOpacite(int opacite) { this.opacite = opacite; }
    void setEchelle(int echelle) { this.echelle = echelle; }
    void setVisible(boolean visible) { this.visible = visible; }

    /** Affiche naturellement le nom du calque dans les composants Swing. */
    @Override
    public String toString() { return nom; }
}
