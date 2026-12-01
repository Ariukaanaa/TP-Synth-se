package metier;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.awt.Color;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Queue;

import javax.imageio.ImageIO;


public class Extraction
{
    private final int tolerance;

    public Extraction(int tolerance)
    {
        this.tolerance = tolerance;
    }

    public static BufferedImage lireImage(File fichier) throws IOException
    {
        String nom = fichier.getName().toLowerCase(Locale.ROOT);

        if (!nom.endsWith(".png") &&
            !nom.endsWith(".jpg") &&
            !nom.endsWith(".jpeg"))
        {
            throw new IOException("Choisis un fichier PNG ou JPEG.");
        }

        BufferedImage image = ImageIO.read(fichier);

        if (image == null) 
        {
            throw new IOException("Impossible de lire cette image.");
        }

        return image;
    }

    public Schema decouper(BufferedImage source, Rectangle selection) 
    {
        Rectangle limites = new Rectangle(0, 0, source.getWidth(), source.getHeight());
        if (!limites.contains(selection)) {
            throw new IllegalArgumentException("La sélection doit rester dans les limites de l’image.");
        }

        int couleurFond = source.getRGB(selection.x, selection.y);
        int finX = selection.x + selection.width;
        int finY = selection.y + selection.height;
        int minX = finX;
        int minY = finY;
        int maxX = -1;
        int maxY = -1;

        // Les pixels distincts du fond définissent le plus petit rectangle à conserver.
        for (int y = selection.y; y < finY; y++) 
        {
            for (int x = selection.x; x < finX; x++) 
            {
                if (!estFond(source.getRGB(x, y), couleurFond)) 
                {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        if (maxX == -1)
            throw new IllegalArgumentException("Aucun schéma détecté dans la sélection.");
        

        int largeur = maxX - minX + 1;
        int hauteur = maxY - minY + 1;
        BufferedImage copie = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < hauteur; y++)
        {
            for (int x = 0; x < largeur; x++) 
                copie.setRGB(x, y, source.getRGB(minX + x, minY + y));
            
        }
        return new Schema(copie, couleurFond);
    }

    public void enleverFond(Schema schema)
    {
        BufferedImage image = schema.image();
        int fond = schema.couleur();
        if ((fond >>> 24) == 0)
        {
            // Les pixels qui correspondent à ce fond sont déjà transparents.
            return;
        }

        int largeur = image.getWidth();
        int hauteur = image.getHeight();
        Queue<Point> file = new LinkedList<Point>();

        // Comme dans RemplirZone (TP2), une file permet de parcourir les voisins.
        // On part des bords pour préserver les zones fermées à l’intérieur du dessin.
        for (int x = 0; x < largeur; x++)
        {
            ajouterFond(image, file, x, 0, fond);
            ajouterFond(image, file, x, hauteur - 1, fond);
        }
        for (int y = 0; y < hauteur; y++)
        {
            ajouterFond(image, file, 0, y, fond);
            ajouterFond(image, file, largeur - 1, y, fond);
        }

        while (!file.isEmpty())
        {
            Point pixel = file.poll();
            ajouterFond(image, file, pixel.x, pixel.y - 1, fond);
            ajouterFond(image, file, pixel.x - 1, pixel.y, fond);
            ajouterFond(image, file, pixel.x, pixel.y + 1, fond);
            ajouterFond(image, file, pixel.x + 1, pixel.y, fond);
        }
    }

    private void ajouterFond(BufferedImage image, Queue<Point> file, int x, int y, int fond)
    {
        if (x < 0 || x >= image.getWidth() || y < 0 || y >= image.getHeight())
            return;
        
        int pixel = image.getRGB(x, y);
        if (estFond(pixel, fond))
        {
            // On enlève l’alpha dès l’ajout pour ne pas visiter deux fois ce pixel.
            image.setRGB(x, y, pixel & 0x00ffffff);
            file.add(new Point(x, y));
        }
    }

    private int ecart(int a, int b) {
        return Math.abs(a - b);
    }

    private boolean estFond(int pixel, int fond) {
        Color c1 = new Color(pixel, true);
        Color c2 = new Color(fond, true);

        return ecart(c1.getRed(), c2.getRed()) <= tolerance
            && ecart(c1.getGreen(), c2.getGreen()) <= tolerance
            && ecart(c1.getBlue(), c2.getBlue()) <= tolerance;
    }

        public BufferedImage redimensionner(BufferedImage image, int largeur, int hauteur)
    {
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);

        double ratioX = (double) image.getWidth() / largeur;
        double ratioY = (double) image.getHeight() / hauteur;

        for (int y = 0; y < hauteur; y++)
        {
            for (int x = 0; x < largeur; x++)
            {
                int debutX = (int) (x * ratioX);
                int finX   = (int) ((x + 1) * ratioX);

                int debutY = (int) (y * ratioY);
                int finY   = (int) ((y + 1) * ratioY);

                if (finX <= debutX) finX = debutX + 1;
                if (finY <= debutY) finY = debutY + 1;

                int r = 0;
                int g = 0;
                int b = 0;
                int a = 0;
                int nbPixels = 0;

                for (int yy = debutY; yy < finY; yy++)
                {
                    for (int xx = debutX; xx < finX; xx++)
                    {
                        int rgb = image.getRGB(xx, yy);

                        a += (rgb >> 24) & 255;
                        r += (rgb >> 16) & 255;
                        g += (rgb >> 8) & 255;
                        b += rgb & 255;

                        nbPixels++;
                    }
                }

                a /= nbPixels;
                r /= nbPixels;
                g /= nbPixels;
                b /= nbPixels;

                int rgb = (a << 24) | (r << 16) | (g << 8) | b;

                resultat.setRGB(x, y, rgb);
            }
        }

        return resultat;
    }

    public Path enregistrer(BufferedImage image, Path dossier) throws IOException
    {
        return enregistrerPngNumerote(image, dossier, "schema");
    }

    public static Path enregistrerPngNumerote(BufferedImage image, Path dossier, String prefixe) throws IOException {
        int numero = 0;

        while (true) {
            Path fichier = dossier.resolve(
                String.format(Locale.ROOT, "%s%03d.png", prefixe, numero)
            );

            OutputStream sortie;
            try {
                sortie = Files.newOutputStream(
                    fichier,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
                );
            } catch (FileAlreadyExistsException e) {
                numero++;      // icii on augmente le numero 
                continue;
            }

            try (sortie) {
                if (!ImageIO.write(image, "PNG", sortie))
                    throw new IOException("L’encodeur PNG est indisponible.");
            } catch (IOException | RuntimeException e) {
                try {
                    Files.deleteIfExists(fichier);
                } catch (IOException nettoyage) {
                    e.addSuppressed(nettoyage);
                }
                throw e;
            }

            return fichier;
        }
    }
}
