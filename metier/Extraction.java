package metier;

import java.awt.Graphics2D;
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
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

public class Extraction {
    private final int tolerance;

    public Extraction(int tolerance) {
        this.tolerance = tolerance;
    }

    public record Schema(BufferedImage image, int couleurFond) {}

    public BufferedImage lireImage(File fichier) throws IOException {
        try (ImageInputStream entree = ImageIO.createImageInputStream(fichier)) {
            if (entree != null) {
                var lecteurs = ImageIO.getImageReaders(entree);
                if (lecteurs.hasNext()) {
                    ImageReader lecteur = lecteurs.next();
                    try {
                        String format = lecteur.getFormatName();
                        if ("png".equalsIgnoreCase(format) || "jpeg".equalsIgnoreCase(format)) {
                            lecteur.setInput(entree);
                            return lecteur.read(0);
                        }
                    } finally {
                        lecteur.dispose();
                    }
                }
            }
        }
        throw new IOException("Impossible de lire cette image. Choisis un fichier PNG ou JPEG.");
    }

    public Schema decouper(BufferedImage source, Rectangle selection) {
        int couleurFond = source.getRGB(selection.x, selection.y);
        int finX = selection.x + selection.width;
        int finY = selection.y + selection.height;
        int minX = finX;
        int minY = finY;
        int maxX = -1;
        int maxY = -1;

        // Les pixels distincts du fond définissent le plus petit rectangle à conserver.
        for (int y = selection.y; y < finY; y++) {
            for (int x = selection.x; x < finX; x++) {
                if (!estFond(source.getRGB(x, y), couleurFond)) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        if (maxX == -1) {
            throw new IllegalArgumentException("Aucun schéma détecté dans la sélection.");
        }

        int largeur = maxX - minX + 1;
        int hauteur = maxY - minY + 1;
        BufferedImage copie = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        copie.setRGB(0, 0, largeur, hauteur,
                source.getRGB(minX, minY, largeur, hauteur, null, 0, largeur), 0, largeur);
        return new Schema(copie, couleurFond);
    }

    public void enleverFond(Schema schema) {
        BufferedImage image = schema.image();
        int largeur = image.getWidth();
        int hauteur = image.getHeight();
        int[] pixels = image.getRGB(0, 0, largeur, hauteur, null, 0, largeur);
        boolean[] visites = new boolean[pixels.length];
        int[] file = new int[pixels.length];
        int fin = 0;

        // Partir des bords et suivre les voisins par leurs côtés préserve les zones fermées.
        for (int x = 0; x < largeur; x++) {
            fin = ajouterFond(x, pixels, visites, file, fin, schema.couleurFond());
            fin = ajouterFond((hauteur - 1) * largeur + x, pixels, visites, file, fin, schema.couleurFond());
        }
        for (int y = 0; y < hauteur; y++) {
            fin = ajouterFond(y * largeur, pixels, visites, file, fin, schema.couleurFond());
            fin = ajouterFond(y * largeur + largeur - 1, pixels, visites, file, fin, schema.couleurFond());
        }
        for (int debut = 0; debut < fin; debut++) {
            int index = file[debut];
            int x = index % largeur;
            int y = index / largeur;
            if (x > 0) {
                fin = ajouterFond(index - 1, pixels, visites, file, fin, schema.couleurFond());
            }
            if (x + 1 < largeur) {
                fin = ajouterFond(index + 1, pixels, visites, file, fin, schema.couleurFond());
            }
            if (y > 0) {
                fin = ajouterFond(index - largeur, pixels, visites, file, fin, schema.couleurFond());
            }
            if (y + 1 < hauteur) {
                fin = ajouterFond(index + largeur, pixels, visites, file, fin, schema.couleurFond());
            }
            pixels[index] &= 0x00ffffff;
        }
        image.setRGB(0, 0, largeur, hauteur, pixels, 0, largeur);
    }

    private int ajouterFond(int index, int[] pixels, boolean[] visites, int[] file, int fin, int fond) {
        if (!visites[index] && estFond(pixels[index], fond)) {
            visites[index] = true;
            file[fin++] = index;
        }
        return fin;
    }

    private boolean estFond(int pixel, int fond) {
        // Les pixels transparents d’un PNG peuvent contenir des valeurs RGB invisibles.
        if ((pixel >>> 24) == 0 || (fond >>> 24) == 0) {
            return (pixel >>> 24) == (fond >>> 24);
        }
        return ecart(pixel, fond, 16) <= tolerance
                && ecart(pixel, fond, 8) <= tolerance
                && ecart(pixel, fond, 0) <= tolerance;
    }

    private int ecart(int pixel, int fond, int decalage) {
        return Math.abs(((pixel >> decalage) & 255) - ((fond >> decalage) & 255));
    }

    public BufferedImage redimensionner(BufferedImage image, int largeur, int hauteur) {
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = resultat.createGraphics();
        dessin.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        dessin.drawImage(image, 0, 0, largeur, hauteur, null);
        dessin.dispose();
        return resultat;
    }

    public Path enregistrer(BufferedImage image, Path dossier) throws IOException {
        for (int numero = 0; ; numero++) {
            Path fichier = dossier.resolve(String.format(Locale.ROOT, "schema%03d.png", numero));
            OutputStream sortie;
            try {
                // CREATE_NEW réserve le nom sans écraser un fichier déjà présent.
                sortie = Files.newOutputStream(fichier, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException e) {
                continue;
            }

            try (sortie) {
                if (!ImageIO.write(image, "PNG", sortie)) {
                    throw new IOException("L’encodeur PNG est indisponible.");
                }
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
