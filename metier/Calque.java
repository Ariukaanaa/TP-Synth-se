package metier;

import java.awt.image.BufferedImage;

public class Calque
{
    private final String nom;
    private final BufferedImage image;
    private int x;
    private int y;
    private int opacite = 50;
    private boolean visible = true;

    public Calque(String nom, BufferedImage image)
    {
        this.nom = nom;
        this.image = image;
    }

    public BufferedImage getImage() { return image; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getOpacite() { return opacite; }
    public boolean estVisible() { return visible; }

    public void placer(int x, int y)
    {
        this.x = x;
        this.y = y;
    }

    public void setOpacite(int opacite) { this.opacite = opacite; }
    public void setVisible(boolean visible) { this.visible = visible; }

    @Override
    public String toString() { return nom; }
}
