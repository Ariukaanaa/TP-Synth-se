package metier;

import java.awt.Color;
import java.awt.image.BufferedImage;

public class Calque
{
    private static final int TOLERANCE_COULEUR = 5;

    private String nom;
    private final BufferedImage imageOriginale;
    private BufferedImage image;
    private int x;
    private int y;
    private int opacite = 50;
    private int echelle = 100;
    private boolean visible = true;

    public Calque(String nom, BufferedImage image)
    {
        this.nom = nom;
        this.imageOriginale = image;
        this.image = image;
    }

    public String getNom() { return nom; }
    public BufferedImage getImage() { return image; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getOpacite() { return opacite; }
    public int getEchelle() { return echelle; }
    public boolean estVisible() { return visible; }

    public int getLargeurAffichee()
    {
        return Math.max(1, (int) Math.round(image.getWidth() * (echelle / 100.0)));
    }

    public int getHauteurAffichee()
    {
        return Math.max(1, (int) Math.round(image.getHeight() * (echelle / 100.0)));
    }

    public void placer(int x, int y)
    {
        this.x = x;
        this.y = y;
    }

    public void setNom(String nom) { this.nom = nom; }
    public void setOpacite(int opacite) { this.opacite = opacite; }
    public void setEchelle(int echelle) { this.echelle = echelle; }
    public void setVisible(boolean visible) { this.visible = visible; }

    public void enleverFond(int xToile, int yToile)
    {
        int xLocal = xToile - x;
        int yLocal = yToile - y;
        int largeurAffichee = getLargeurAffichee();
        int hauteurAffichee = getHauteurAffichee();
        if (xLocal < 0 || yLocal < 0 || xLocal >= largeurAffichee || yLocal >= hauteurAffichee)
            throw new IllegalArgumentException("Clique sur la couleur à enlever dans le calque sélectionné.");

        int largeur = imageOriginale.getWidth();
        int hauteur = imageOriginale.getHeight();
        int xPixel = (int) ((2L * xLocal + 1) * largeur / (2L * largeurAffichee));
        int yPixel = (int) ((2L * yLocal + 1) * hauteur / (2L * hauteurAffichee));
        Color fond = new Color(imageOriginale.getRGB(xPixel, yPixel), true);
        if (fond.getAlpha() == 0)
            throw new IllegalArgumentException("Ce pixel est déjà transparent. Choisis une couleur visible.");

        // Chaque prélèvement repart de l’image d’origine et modifie uniquement ce calque.
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        for (int ligne = 0; ligne < hauteur; ligne++) {
            for (int colonne = 0; colonne < largeur; colonne++) {
                int pixel = imageOriginale.getRGB(colonne, ligne);
                Color couleur = new Color(pixel, true);
                if (couleur.getAlpha() != 0 && couleurProche(couleur, fond))
                    pixel &= 0x00ffffff;
                resultat.setRGB(colonne, ligne, pixel);
            }
        }
        image = resultat;
    }

    private boolean couleurProche(Color couleur, Color fond)
    {
        return Math.abs(couleur.getRed() - fond.getRed()) <= TOLERANCE_COULEUR
                && Math.abs(couleur.getGreen() - fond.getGreen()) <= TOLERANCE_COULEUR
                && Math.abs(couleur.getBlue() - fond.getBlue()) <= TOLERANCE_COULEUR;
    }

    @Override
    public String toString() { return nom; }
}
