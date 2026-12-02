package metier;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Queue;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.awt.Point;
import java.util.LinkedList;
import javax.imageio.ImageIO;


/**
 * Service métier responsable de la lecture, du découpage, du
 * redimensionnement et de l'enregistrement des images.
 */
public class Extraction
{
    private final int tolerance;

    public Extraction(int tolerance)
    {
        this.tolerance = tolerance;
    }

    /** Lit un fichier PNG, JPEG ou CALQUE et vérifie que son contenu est décodable. */
    public static BufferedImage lireImage(File fichier) throws IOException
    {
        String nom = fichier.getName().toLowerCase(Locale.ROOT);

        if (!nom.endsWith(".png") &&
            !nom.endsWith(".jpg") &&
            !nom.endsWith(".jpeg") &&
            !nom.endsWith(".calque"))
        {
            throw new IOException("Choisis un fichier PNG, JPEG ou CALQUE.");
        }

        BufferedImage image = ImageIO.read(fichier);
        if (image == null && nom.endsWith(".calque"))
            image = lireApercuCalque(fichier);

        if (image == null) 
        {
            throw new IOException("Impossible de lire cette image.");
        }

        return image;
    }

    /** Lit l'aperçu composite contenu dans une archive CALQUE multi-calques. */
    private static BufferedImage lireApercuCalque(File fichier) throws IOException
    {
        try (ZipFile archive = new ZipFile(fichier)) {
            ZipEntry entree = archive.getEntry("apercu.png");
            if (entree == null)
                throw new IOException("Le fichier CALQUE ne contient pas d'aperçu.");
            try (InputStream contenu = archive.getInputStream(entree)) {
                return ImageIO.read(contenu);
            }
        }
    }

    /** Découpe le contenu utile et rend transparent le fond relié au bord. */
    public BufferedImage decouper(BufferedImage source, Rectangle selection)
    {
        Rectangle limites = new Rectangle(0, 0, source.getWidth(), source.getHeight());
        if (!limites.contains(selection)) {
            throw new IllegalArgumentException("La sélection doit rester dans les limites de l’image.");
        }

        int couleurFond = source.getRGB(selection.x, selection.y);
        if (!bordUniforme(source, selection, couleurFond)) {
            throw new IllegalArgumentException(
                    "Les quatre côtés doivent être de la même couleur. Laisse une marge de fond autour du schéma.");
        }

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

        supprimerFondExterieur(copie, couleurFond);
        
        return copie ; 
    }

    private void supprimerFondExterieur(BufferedImage image, int couleurFond)
    {
        int largeur = image.getWidth();
        int hauteur = image.getHeight();

        boolean[][] visite = new boolean[largeur][hauteur];
        Queue<Point> file = new LinkedList<>();

        // Ajouter les pixels du bord
        for (int x = 0; x < largeur; x++)
        {
            ajouter(image, x, 0, couleurFond, visite, file);
            ajouter(image, x, hauteur - 1, couleurFond, visite, file);
        }

        for (int y = 0; y < hauteur; y++)
        {
            ajouter(image, 0, y, couleurFond, visite, file);
            ajouter(image, largeur - 1, y, couleurFond, visite, file);
        }

        while (!file.isEmpty())
        {
            Point p = file.poll();

            image.setRGB(p.x, p.y, 0x00000000);

            ajouter(image, p.x - 1, p.y, couleurFond, visite, file);
            ajouter(image, p.x + 1, p.y, couleurFond, visite, file);
            ajouter(image, p.x, p.y - 1, couleurFond, visite, file);
            ajouter(image, p.x, p.y + 1, couleurFond, visite, file);
        }
    }
    
    private void ajouter(BufferedImage image,
                        int x,
                        int y,
                        int couleurFond,
                        boolean[][] visite,
                        Queue<Point> file)
    {
        if (x < 0 || y < 0 ||
            x >= image.getWidth() ||
            y >= image.getHeight())
            return;

        if (visite[x][y])
            return;

        if (!estFond(image.getRGB(x, y), couleurFond))
            return;

        visite[x][y] = true;
        file.add(new Point(x, y));
    }

    private boolean bordUniforme(BufferedImage source, Rectangle selection, int couleurFond)
    {
        int gauche = selection.x;
        int droite = gauche + selection.width - 1;
        int haut = selection.y;
        int bas = haut + selection.height - 1;

        for (int x = gauche; x <= droite; x++) {
            if (!estFond(source.getRGB(x, haut), couleurFond)
                    || !estFond(source.getRGB(x, bas), couleurFond)) {
                return false;
            }
        }
        for (int y = haut + 1; y < bas; y++) {
            if (!estFond(source.getRGB(gauche, y), couleurFond)
                    || !estFond(source.getRGB(droite, y), couleurFond)) {
                return false;
            }
        }
        return true;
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

    /** Redimensionne une image par moyenne des pixels de chaque zone source. */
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

    /** Enregistre une image extraite dans le prochain fichier schemaNNN.png libre. */
    public Path enregistrer(BufferedImage image, Path dossier) throws IOException
    {
        return enregistrerPngNumerote(image, dossier, "schema");
    }

    /** Enregistre une image PNG numérotée sans écraser de fichier existant. */
    public static Path enregistrerPngNumerote(BufferedImage image, Path dossier, String prefixe) throws IOException {
        return enregistrerImageNumerote(image, dossier, prefixe, "png");
    }

    private static Path enregistrerImageNumerote(BufferedImage image, Path dossier, String prefixe,
            String extension) throws IOException {
        int numero = 0;

        while (true) {
            Path fichier = dossier.resolve(
                String.format(Locale.ROOT, "%s%03d.%s", prefixe, numero, extension)
            );

            OutputStream sortie;
            try {
                sortie = Files.newOutputStream(
                    fichier,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
                );
            } catch (FileAlreadyExistsException e) {
                // Le nom existe déjà : chercher le prochain numéro libre.
                numero++;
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
