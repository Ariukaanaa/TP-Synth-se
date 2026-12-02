package metier;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

/**
 * Service de persistance du format de projet {@code .calque}.
 *
 * Un fichier CALQUE est une archive ZIP versionnée. Elle contient un manifeste,
 * une image PNG par calque, le dessin transparent et un aperçu composite. Les
 * calques ne sont donc pas aplatis lors de l'enregistrement.
 */
public final class FichierCalque
{
    /** Identifiant qui permet de distinguer notre manifeste d'un autre ZIP. */
    private static final String FORMAT = "TP-Synthese-Calque";

    /** Version du schéma de manifeste, à augmenter lors d'un changement incompatible. */
    private static final int VERSION = 1;

    /** Classe utilitaire statique : aucune instance n'est nécessaire. */
    private FichierCalque() { }

    /**
     * Enregistre le document dans le prochain fichier {@code calqueNNN.calque}
     * disponible, sans écraser un projet existant.
     */
    public static Path enregistrerNumerote(DocumentCalques document, Dessin dessin,
            int largeur, int hauteur, Path dossier) throws IOException
    {
        // La numérotation commence toujours à zéro dans le dossier choisi.
        int numero = 0;
        while (true) {
            Path fichier = dossier.resolve(String.format(Locale.ROOT,
                    "calque%03d.calque", numero));
            try {
                // CREATE_NEW garantit au niveau du système qu'aucun fichier n'est écrasé.
                enregistrerNouveau(document, dessin, largeur, hauteur, fichier);
                return fichier;
            } catch (FileAlreadyExistsException e) {
                // Un projet porte déjà ce numéro : essayer le suivant.
                numero++;
            }
        }
    }

    /** Crée une nouvelle archive de projet à l'emplacement demandé. */
    private static void enregistrerNouveau(DocumentCalques document, Dessin dessin,
            int largeur, int hauteur, Path fichier) throws IOException
    {
        // Ouvre d'abord le fichier de manière exclusive, puis l'enveloppe dans un ZIP.
        OutputStream sortie = Files.newOutputStream(fichier,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (sortie; ZipOutputStream archive = new ZipOutputStream(sortie)) {
            // Le manifeste est écrit en premier pour rendre la structure facile à inspecter.
            ecrireManifeste(archive, document, dessin, largeur, hauteur);

            // Chaque calque garde son propre fichier PNG et reste donc séparé des autres.
            for (int i = 0; i < document.getNombreCalques(); i++) {
                ecrirePng(archive, cheminImage(i), document.getCalque(i).getImage());
            }

            // Le dessin n'est ajouté que s'il contient réellement des traits.
            if (dessin.contientTraits())
                ecrirePng(archive, "dessin.png", dessin.creerImage(largeur, hauteur));
            // L'aperçu permet une lecture rapide sans reconstruire tout le document.
            ecrirePng(archive, "apercu.png",
                    creerApercu(document, dessin, largeur, hauteur));
        } catch (IOException | RuntimeException e) {
            // Une archive partielle serait inutilisable : elle est supprimée en cas d'erreur.
            try {
                Files.deleteIfExists(fichier);
            } catch (IOException nettoyage) {
                // Conserve l'erreur de nettoyage sans masquer la cause initiale.
                e.addSuppressed(nettoyage);
            }
            throw e;
        }
    }

    /** Décrit la toile et les propriétés de chaque calque dans le manifeste. */
    private static void ecrireManifeste(ZipOutputStream archive, DocumentCalques document,
            Dessin dessin, int largeur, int hauteur) throws IOException
    {
        // Properties fournit un format texte simple, lisible et sans bibliothèque externe.
        Properties manifeste = new Properties();

        // Métadonnées globales du projet.
        manifeste.setProperty("format", FORMAT);
        manifeste.setProperty("version", Integer.toString(VERSION));
        manifeste.setProperty("toile.largeur", Integer.toString(largeur));
        manifeste.setProperty("toile.hauteur", Integer.toString(hauteur));
        manifeste.setProperty("calques.nombre", Integer.toString(document.getNombreCalques()));
        manifeste.setProperty("dessin.present", Boolean.toString(dessin.contientTraits()));
        // Le dessin est une entrée optionnelle de l'archive.
        if (dessin.contientTraits())
            manifeste.setProperty("dessin.fichier", "dessin.png");

        for (int i = 0; i < document.getNombreCalques(); i++) {
            Calque calque = document.getCalque(i);

            // Chaque clé est préfixée par l'indice afin de conserver l'ordre de la pile.
            String prefixe = "calque." + i + ".";
            manifeste.setProperty(prefixe + "fichier", cheminImage(i));
            manifeste.setProperty(prefixe + "nom", calque.getNom());
            manifeste.setProperty(prefixe + "x", Integer.toString(calque.getX()));
            manifeste.setProperty(prefixe + "y", Integer.toString(calque.getY()));
            manifeste.setProperty(prefixe + "opacite", Integer.toString(calque.getOpacite()));
            manifeste.setProperty(prefixe + "echelle", Integer.toString(calque.getEchelle()));
            manifeste.setProperty(prefixe + "visible", Boolean.toString(calque.estVisible()));
        }

        // Properties.store écrit directement dans l'entrée ZIP actuellement ouverte.
        archive.putNextEntry(new ZipEntry("manifeste.properties"));
        manifeste.store(archive, "Projet de calques TP Synthese");
        archive.closeEntry();
    }

    /** Écrit une image PNG sans fermer l'archive qui la contient. */
    private static void ecrirePng(ZipOutputStream archive, String chemin, BufferedImage image)
            throws IOException
    {
        // Une entrée ZIP joue le rôle d'un fichier virtuel dans l'archive.
        archive.putNextEntry(new ZipEntry(chemin));
        if (!ImageIO.write(image, "PNG", archive))
            throw new IOException("L'encodeur PNG est indisponible.");
        archive.closeEntry();
    }

    /** Construit l'aperçu aplati en respectant l'ordre et l'affichage des calques. */
    private static BufferedImage creerApercu(DocumentCalques document, Dessin dessin,
            int largeur, int hauteur)
    {
        // TYPE_INT_ARGB conserve la transparence des zones non dessinées.
        BufferedImage apercu = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphique = apercu.createGraphics();

        // Le parcours suit l'ordre du fond vers le premier plan.
        for (Calque calque : document.getCalques()) {
            // Les calques masqués ou totalement transparents n'affectent pas l'aperçu.
            if (calque.estVisible() && calque.getOpacite() > 0) {
                // Conversion du pourcentage entier en coefficient alpha flottant.
                graphique.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, calque.getOpacite() / 100f));
                // La position et les dimensions affichées reproduisent exactement la toile.
                graphique.drawImage(calque.getImage(), calque.getX(), calque.getY(),
                        calque.getLargeurAffichee(), calque.getHauteurAffichee(), null);
            }
        }
        // Les traits sont toujours dessinés au-dessus des images de calque.
        if (dessin.contientTraits()) {
            graphique.setComposite(AlphaComposite.SrcOver);
            graphique.drawImage(dessin.creerImage(largeur, hauteur), 0, 0, null);
        }
        // Libère les ressources natives associées au contexte graphique.
        graphique.dispose();
        return apercu;
    }

    /** Retourne le chemin stable de l'image d'un calque dans l'archive. */
    private static String cheminImage(int index)
    {
        return String.format(Locale.ROOT, "calques/%03d.png", index);
    }
}
