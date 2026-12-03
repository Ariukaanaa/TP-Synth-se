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
    /** Écart maximal autorisé entre deux composantes RVB considérées identiques. */
    private final int tolerance;

    /** Configure la sensibilité utilisée pour reconnaître la couleur de fond. */
    public Extraction(int tolerance)
    {
        this.tolerance = tolerance;
    }

    /** Lit un fichier PNG, JPEG ou CALQUE et vérifie que son contenu est décodable. */
    public static BufferedImage lireImage(File fichier) throws IOException
    {
        // Locale.ROOT rend la conversion indépendante de la langue du système.
        String nom = fichier.getName().toLowerCase(Locale.ROOT);

        // La vérification précoce fournit un message plus clair qu'un échec d'ImageIO.
        if (!nom.endsWith(".png") &&
            !nom.endsWith(".jpg") &&
            !nom.endsWith(".jpeg") &&
            !nom.endsWith(".calque"))
        {
            throw new IOException("Choisis un fichier PNG, JPEG ou CALQUE.");
        }

        // ImageIO reconnaît le contenu binaire, y compris les anciens .calque en PNG.
        BufferedImage image = ImageIO.read(fichier);

        // Le nouveau format CALQUE est un ZIP : son aperçu doit être extrait explicitement.
        if (image == null && nom.endsWith(".calque"))
            image = lireApercuCalque(fichier);

        // ImageIO renvoie null lorsqu'aucun lecteur ne reconnaît les octets du fichier.
        if (image == null) 
        {
            throw new IOException("Impossible de lire cette image.");
        }

        return image;
    }

    /** Lit l'aperçu composite contenu dans une archive CALQUE multi-calques. */
    private static BufferedImage lireApercuCalque(File fichier) throws IOException
    {
        // try-with-resources ferme l'archive même si la lecture du PNG échoue.
        try (ZipFile archive = new ZipFile(fichier)) {
            // FichierCalque garantit ce nom stable dans toutes les archives version 1.
            ZipEntry entree = archive.getEntry("apercu.png");
            if (entree == null)
                throw new IOException("Le fichier CALQUE ne contient pas d'aperçu.");
            // Le flux de l'entrée est lui aussi fermé immédiatement après décodage.
            try (InputStream contenu = archive.getInputStream(entree)) {
                return ImageIO.read(contenu);
            }
        }
    }

    /** Supprime le fond extérieur puis recadre l'image autour des pixels restants. */
    public BufferedImage decouper(BufferedImage source, Rectangle selection)
    {
        // Rectangle couvrant exactement tous les pixels valides de la source.
        Rectangle limites = new Rectangle(0, 0, source.getWidth(), source.getHeight());

        // Cette validation protège tous les getRGB suivants d'un dépassement d'indice.
        if (!limites.contains(selection)) {
            throw new IllegalArgumentException("La sélection doit rester dans les limites de l’image.");
        }

        // Le coin supérieur gauche sert de couleur de référence pour le fond.
        int couleurFond = source.getRGB(selection.x, selection.y);

        // Une bordure uniforme sert de point de départ pour retirer le fond extérieur.
        if (!bordUniforme(source, selection, couleurFond)) {
            throw new IllegalArgumentException(
                    "Les quatre côtés doivent être de la même couleur. Laisse une marge de fond autour du schéma.");
        }
        BufferedImage copie = copierZone(source, selection);
        supprimerFondExterieur(copie, couleurFond);
        return recadrerContenu(copie);
    }

    /** Copie les pixels d'une zone dans une image indépendante avec canal alpha. */
    private static BufferedImage copierZone(BufferedImage source, Rectangle zone)
    {
        BufferedImage copie = new BufferedImage(zone.width, zone.height, BufferedImage.TYPE_INT_ARGB);
        int[] ligne = new int[zone.width];
        for (int y = 0; y < zone.height; y++) {
            source.getRGB(zone.x, zone.y + y, zone.width, 1, ligne, 0, zone.width);
            copie.setRGB(0, y, zone.width, 1, ligne, 0, zone.width);
        }
        return copie;
    }

    /** Retire les marges transparentes autour du plus petit rectangle contenant le schéma. */
    private static BufferedImage recadrerContenu(BufferedImage image)
    {
        int gauche = image.getWidth();
        int haut = image.getHeight();
        int droite = -1;
        int bas = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) == 0)
                    continue;
                gauche = Math.min(gauche, x);
                haut = Math.min(haut, y);
                droite = Math.max(droite, x);
                bas = Math.max(bas, y);
            }
        }
        if (droite < 0)
            throw new IllegalArgumentException("Aucun schéma détecté dans la sélection.");

        return copierZone(image, new Rectangle(gauche, haut, droite - gauche + 1, bas - haut + 1));
    }

    /**
     * Effectue un parcours en largeur depuis tous les bords pour rendre le fond
     * extérieur transparent sans supprimer une zone fermée de même couleur.
     */
    private void supprimerFondExterieur(BufferedImage image, int couleurFond)
    {
        int largeur = image.getWidth();
        int hauteur = image.getHeight();

        // visite[x][y] empêche d'ajouter plusieurs fois le même pixel à la file.
        boolean[][] visite = new boolean[largeur][hauteur];

        // La file FIFO produit un parcours en largeur des pixels voisins.
        Queue<Point> file = new LinkedList<>();

        // Initialisation avec les bords horizontalement opposés.
        for (int x = 0; x < largeur; x++)
        {
            ajouter(image, x, 0, couleurFond, visite, file);
            ajouter(image, x, hauteur - 1, couleurFond, visite, file);
        }

        // Initialisation avec les bords verticalement opposés.
        for (int y = 0; y < hauteur; y++)
        {
            ajouter(image, 0, y, couleurFond, visite, file);
            ajouter(image, largeur - 1, y, couleurFond, visite, file);
        }

        // Chaque pixel de fond atteint devient transparent puis propage la recherche.
        while (!file.isEmpty())
        {
            Point p = file.poll();

            // Une valeur ARGB nulle représente un pixel entièrement transparent.
            image.setRGB(p.x, p.y, 0x00000000);

            // Le voisinage à quatre directions évite les connexions uniquement diagonales.
            ajouter(image, p.x - 1, p.y, couleurFond, visite, file);
            ajouter(image, p.x + 1, p.y, couleurFond, visite, file);
            ajouter(image, p.x, p.y - 1, couleurFond, visite, file);
            ajouter(image, p.x, p.y + 1, couleurFond, visite, file);
        }
    }
    
    /** Ajoute un pixel valide de couleur de fond à la file du parcours. */
    private void ajouter(BufferedImage image,
                        int x,
                        int y,
                        int couleurFond,
                        boolean[][] visite,
                        Queue<Point> file)
    {
        // Premier filtre : les coordonnées doivent appartenir à l'image.
        if (x < 0 || y < 0 ||
            x >= image.getWidth() ||
            y >= image.getHeight())
            return;

        // Deuxième filtre : un pixel déjà rencontré ne doit pas revenir dans la file.
        if (visite[x][y])
            return;

        // Troisième filtre : le contenu du schéma arrête la propagation.
        if (!estFond(image.getRGB(x, y), couleurFond))
            return;

        // Marquer avant l'ajout empêche deux voisins d'insérer le même point.
        visite[x][y] = true;
        file.add(new Point(x, y));
    }

    /** Vérifie que les quatre côtés du rectangle correspondent au fond. */
    private boolean bordUniforme(BufferedImage source, Rectangle selection, int couleurFond)
    {
        int gauche = selection.x;
        int droite = gauche + selection.width - 1;
        int haut = selection.y;
        int bas = haut + selection.height - 1;

        // Contrôle simultané du bord supérieur et du bord inférieur.
        for (int x = gauche; x <= droite; x++) {
            if (!estFond(source.getRGB(x, haut), couleurFond)
                    || !estFond(source.getRGB(x, bas), couleurFond)) {
                return false;
            }
        }
        // Les coins ont déjà été testés : la seconde boucle peut les ignorer.
        for (int y = haut + 1; y < bas; y++) {
            if (!estFond(source.getRGB(gauche, y), couleurFond)
                    || !estFond(source.getRGB(droite, y), couleurFond)) {
                return false;
            }
        }
        return true;
    }

    /** Un pixel transparent appartient déjà au fond, quelle que soit sa couleur RVB. */
    private boolean estFond(int pixel, int fond) {
        if ((pixel >>> 24) == 0)
            return true;
        return (fond >>> 24) != 0 && couleursProches(pixel, fond, tolerance);
    }

    /** Compare les composantes RVB indépendamment de la transparence. */
    static boolean couleursProches(int pixel, int fond, int tolerance) {
        Color c1 = new Color(pixel, true);
        Color c2 = new Color(fond, true);

        return Math.abs(c1.getRed() - c2.getRed()) <= tolerance
            && Math.abs(c1.getGreen() - c2.getGreen()) <= tolerance
            && Math.abs(c1.getBlue() - c2.getBlue()) <= tolerance;
    }

    /** Redimensionne une image par moyenne des pixels de chaque zone source. */
    public BufferedImage redimensionner(BufferedImage image, int largeur, int hauteur)
    {
        // Le résultat garde un canal alpha, contrairement à TYPE_INT_RGB.
        BufferedImage resultat = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);

        // Ces rapports indiquent combien de pixels source correspondent à un pixel final.
        double ratioX = (double) image.getWidth() / largeur;
        double ratioY = (double) image.getHeight() / hauteur;

        // Parcours de chaque pixel de destination.
        for (int y = 0; y < hauteur; y++)
        {
            for (int x = 0; x < largeur; x++)
            {
                // Coordonnées de la zone source associée au pixel (x, y).
                int debutX = (int) (x * ratioX);
                int finX   = (int) ((x + 1) * ratioX);

                int debutY = (int) (y * ratioY);
                int finY   = (int) ((y + 1) * ratioY);

                // En cas d'agrandissement, assure une zone d'au moins un pixel source.
                if (finX <= debutX) finX = debutX + 1;
                if (finY <= debutY) finY = debutY + 1;

                // Sommes des quatre canaux avant calcul de la moyenne.
                int r = 0;
                int g = 0;
                int b = 0;
                int a = 0;
                int nbPixels = 0;

                // Accumulation de tous les pixels appartenant à la zone source.
                for (int yy = debutY; yy < finY; yy++)
                {
                    for (int xx = debutX; xx < finX; xx++)
                    {
                        int rgb = image.getRGB(xx, yy);

                        // Décompose l'entier ARGB par décalages binaires.
                        a += (rgb >> 24) & 255;
                        r += (rgb >> 16) & 255;
                        g += (rgb >> 8) & 255;
                        b += rgb & 255;

                        nbPixels++;
                    }
                }

                // Moyenne arithmétique de chaque canal.
                a /= nbPixels;
                r /= nbPixels;
                g /= nbPixels;
                b /= nbPixels;

                // Recompose les quatre octets dans un unique entier ARGB.
                int rgb = (a << 24) | (r << 16) | (g << 8) | b;

                resultat.setRGB(x, y, rgb);
            }
        }

        return resultat;
    }

    /** Enregistre une image extraite dans le prochain fichier schemaNNN.png libre. */
    public Path enregistrer(BufferedImage image, Path dossier) throws IOException
    {
        // Les schémas utilisent tous le même préfixe et une extension PNG.
        return enregistrerPngNumerote(image, dossier, "schema");
    }

    /** Enregistre une image PNG numérotée sans écraser de fichier existant. */
    public static Path enregistrerPngNumerote(BufferedImage image, Path dossier, String prefixe) throws IOException {
        // Cette méthode publique fixe le format tout en réutilisant la logique générique.
        return enregistrerImageNumerote(image, dossier, prefixe, "png");
    }

    /** Recherche un nom libre puis encode l'image sans risque d'écrasement. */
    private static Path enregistrerImageNumerote(BufferedImage image, Path dossier, String prefixe,
            String extension) throws IOException {
        // Le premier nom testé sera, par exemple, schema000.png.
        int numero = 0;

        while (true) {
            // Locale.ROOT garantit des chiffres indépendants des paramètres régionaux.
            Path fichier = dossier.resolve(
                String.format(Locale.ROOT, "%s%03d.%s", prefixe, numero, extension)
            );

            // La création est effectuée avant l'encodage pour réserver le nom.
            OutputStream sortie;
            try {
                // CREATE_NEW échoue atomiquement si un autre fichier porte déjà ce nom.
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

                // try-with-resources ferme le fichier après l'écriture du PNG.
            try (sortie) {
                if (!ImageIO.write(image, "PNG", sortie))
                    throw new IOException("L’encodeur PNG est indisponible.");
            } catch (IOException | RuntimeException e) {
                // Un fichier partiel ne doit jamais rester dans le dossier utilisateur.
                try {
                    Files.deleteIfExists(fichier);
                } catch (IOException nettoyage) {
                    // La cause principale reste l'erreur d'encodage ou d'écriture.
                    e.addSuppressed(nettoyage);
                }
                throw e;
            }

            return fichier;
        }
    }
}
