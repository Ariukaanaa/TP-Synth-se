package controlleur;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import metier.Calque;
import metier.Dessin;
import metier.CopieTraits;
import metier.DocumentCalques;
import metier.Extraction;
import metier.FichierCalque;
import vue.Fenetre;

/**
 * Contrôleur unique de l'application.
 *
 * La vue transmet toutes les intentions de l'utilisateur à cette façade. Le
 * contrôleur valide les paramètres simples puis délègue les calculs et les
 * mutations aux classes du paquet {@code metier}.
 */
public class Controller
{
    /** Service métier configuré avec la tolérance de détection du fond. */
    private final Extraction extraction = new Extraction(15);

    /** Images découpées, conservées dans le même ordre que la liste de la vue. */
    private final List<BufferedImage> schemas = new ArrayList<>();

    /** Image originale sur laquelle les prochaines sélections seront découpées. */
    private BufferedImage source;

    /** Ouvre l'image source utilisée par l'outil de découpage. */
    public BufferedImage ouvrirImage(File fichier) throws IOException
    {
        // La lecture est effectuée par le métier; le contrôleur retient le résultat.
        source = Extraction.lireImage(fichier);
        return source;
    }

    /** Lit une image destinée à devenir un calque, sans changer l'image source. */
    public BufferedImage importerImageCalque(File fichier) throws IOException
    {
        // Contrairement à ouvrirImage, cette opération ne remplace pas la source de découpage.
        return Extraction.lireImage(fichier);
    }

    /** Extrait le schéma contenu dans la sélection courante. */
    public BufferedImage decouper(Rectangle selection)
    {
        // Le contrôleur bloque les commandes incohérentes avant d'appeler le métier.
        if (source == null || selection == null || selection.isEmpty())
            throw new IllegalArgumentException("Trace un rectangle autour du schéma à découper.");
        
        // L'algorithme de détection et de transparence appartient à Extraction.
        BufferedImage schema = extraction.decouper(source, selection);

        // L'indice de cette liste devient l'identifiant utilisé par PanneauResultats.
        schemas.add(schema);
        return schema;
    }

    /** Retourne une image extraite en lecture pour son affichage. */
    public BufferedImage imageExtraite(int index) { return schemas.get(index); }

    /** Enregistre une image extraite, avec redimensionnement optionnel. */
    public Path enregistrer(int index, Path dossier, String largeur, String hauteur) throws IOException
    {
        // Travaille sur une référence locale afin de pouvoir la remplacer par une version redimensionnée.
        BufferedImage image = imageExtraite(index);

        // Les deux textes sont simultanément null lorsque l'option est décochée.
        if (largeur != null && hauteur != null)
        {
            // Convertit les chaînes de la vue en dimensions métier validées.
            int pixelsX = lireDimension(largeur);
            int pixelsY = lireDimension(hauteur);

            // Le cast long empêche le produit de déborder avant la comparaison.
            if ((long) pixelsX * pixelsY > Integer.MAX_VALUE - 8)
                throw new IllegalArgumentException("Les dimensions demandées sont trop grandes.");
            
            try {
                // Le traitement potentiellement coûteux est délégué au service d'image.
                image = extraction.redimensionner(image, pixelsX, pixelsY);
            } catch (OutOfMemoryError e) {
                // Transforme une erreur technique de la JVM en message destiné à l'utilisateur.
                throw new IllegalArgumentException("Mémoire insuffisante pour ces dimensions.", e);
            }
        }

        // Le service choisit lui-même le prochain nom schemaNNN.png disponible.
        return extraction.enregistrer(image, dossier);
    }

    // ---------------------------------------------------------------------
    // Commandes relatives à la pile de calques.
    // ---------------------------------------------------------------------

    /** Crée le modèle indépendant associé à un nouvel onglet de calques. */
    public DocumentCalques creerDocumentCalques()
    {
        return new DocumentCalques();
    }

    /** Crée le modèle vectoriel associé à un nouvel onglet. */
    public Dessin creerDessin()
    {
        return new Dessin();
    }

    /** Ajoute une image à la pile de calques. */
    public Calque ajouterCalque(DocumentCalques document, String nom, BufferedImage image)
    {
        return document.ajouterCalque(nom, image);
    }

    /** Renomme un calque du document. */
    public void renommerCalque(DocumentCalques document, int index, String nom)
    {
        document.renommerCalque(index, nom);
    }

    /** Modifie l'opacité des calques sélectionnés. */
    public void modifierOpacite(DocumentCalques document, int[] indices, int opacite)
    {
        document.modifierOpacite(indices, opacite);
    }

    /** Modifie l'échelle d'un calque. */
    public void modifierEchelle(DocumentCalques document, int index, int echelle)
    {
        document.modifierEchelle(index, echelle);
    }

    /** Affiche ou masque les calques sélectionnés. */
    public void modifierVisibilite(DocumentCalques document, int[] indices, boolean visible)
    {
        document.modifierVisibilite(indices, visible);
    }

    /** Change la position d'un calque dans la pile. */
    public void changerOrdreCalque(DocumentCalques document, int index, int destination)
    {
        document.changerOrdre(index, destination);
    }

    /** Retire les calques désignés du document. */
    public void retirerCalques(DocumentCalques document, int[] indices)
    {
        document.retirerCalques(indices);
    }

    /** Transmet la sélection de la liste Swing au modèle. */
    public void selectionnerCalques(DocumentCalques document, int[] indices)
    {
        document.selectionnerCalques(indices);
    }

    /** Indique si un calque appartient à la sélection active. */
    public boolean estCalqueSelectionne(DocumentCalques document, Calque calque)
    {
        return document.estSelectionne(calque);
    }

    /** Transmet au modèle le point prélevé avec la pipette. */
    public void supprimerCouleurFond(DocumentCalques document, Point point)
    {
        document.supprimerCouleurFond(point);
    }

    /** Démarre un déplacement groupé. */
    public void commencerDeplacementCalques(DocumentCalques document, Point souris)
    {
        document.commencerDeplacement(souris);
    }

    /** Termine le déplacement groupé courant. */
    public void terminerDeplacementCalques(DocumentCalques document)
    {
        document.terminerDeplacement();
    }

    /** Indique si la souris pilote actuellement un déplacement de calques. */
    public boolean peutDeplacerCalques(DocumentCalques document)
    {
        return document.peutDeplacer();
    }

    /** Déplace les calques sélectionnés jusqu'à la position demandée. */
    public void deplacerCalques(DocumentCalques document, Point souris)
    {
        document.deplacer(souris);
    }

    // ---------------------------------------------------------------------
    // Persistance du projet multi-calques.
    // ---------------------------------------------------------------------

    /** Enregistre tous les calques et le dessin dans un projet .calque. */
    public Path enregistrerCalque(DocumentCalques document, Dessin dessin,
            int largeur, int hauteur, Path dossier) throws IOException
    {
        return FichierCalque.enregistrerNumerote(
                document, dessin, largeur, hauteur, dossier);
    }

    // ---------------------------------------------------------------------
    // Commandes relatives aux traits vectoriels placés au-dessus des calques.
    // ---------------------------------------------------------------------

    /** Ajoute un trait vectoriel au dessin. */
    public void ajouterTrait(Dessin dessin, Area forme, Color couleur)
    {
        dessin.ajouterTrait(forme, couleur);
    }

    /** Désélectionne les traits du dessin. */
    public void annulerSelectionTraits(Dessin dessin)
    {
        dessin.annulerSelection();
    }

    /** Prépare le redimensionnement de la sélection. */
    public void commencerRedimensionnementTraits(Dessin dessin)
    {
        dessin.commencerRedimensionnement();
    }

    /** Redimensionne la sélection et retourne ses nouvelles limites. */
    public Rectangle redimensionnerTraits(Dessin dessin, Point depart, Point arrivee)
    {
        return dessin.redimensionnerSelection(depart, arrivee);
    }

    /** Déplace les traits sélectionnés. */
    public Rectangle deplacerTraits(Dessin dessin, int dx, int dy)
    {
        return dessin.deplacerSelection(dx, dy);
    }

    /** Termine la transformation vectorielle courante. */
    public void terminerTransformationTraits(Dessin dessin)
    {
        dessin.terminerTransformation();
    }

    /** Sélectionne le trait supérieur situé sous le point. */
    public void selectionnerTrait(Dessin dessin, Point point, double rayon)
    {
        dessin.selectionnerAuPoint(point, rayon);
    }

    /** Sélectionne les traits qui croisent un rectangle. */
    public void selectionnerTraits(Dessin dessin, Rectangle rectangle)
    {
        dessin.selectionnerDans(rectangle);
    }

    /** Copie la sélection ou l'ensemble du dessin. */
    public CopieTraits copierTraits(Dessin dessin, boolean tout)
    {
        return dessin.copier(tout);
    }

    /** Supprime les traits sélectionnés. */
    public void supprimerTraitsSelectionnes(Dessin dessin)
    {
        dessin.supprimerSelection();
    }

    /** Colle une copie de traits et retourne les limites du résultat. */
    public Rectangle collerTraits(Dessin dessin, CopieTraits copie, int decalage)
    {
        return dessin.coller(copie, decalage);
    }

    /** Annule le dernier trait ajouté. */
    public void annulerDernierTrait(Dessin dessin)
    {
        dessin.annulerDernierTrait();
    }

    /** Efface tous les traits. */
    public void effacerTraits(Dessin dessin)
    {
        dessin.effacer();
    }

    /** Soustrait du dessin la surface parcourue par la gomme. */
    public void gommerTraits(Dessin dessin, Area passage)
    {
        dessin.gommer(passage);
    }

    /** Convertit et valide une dimension saisie dans la vue. */
    private int lireDimension(String texte)
    {
        try {
            // strip accepte une saisie entourée d'espaces sans l'interpréter comme invalide.
            int valeur = Integer.parseInt(texte.strip());
            if (valeur > 0) {
                return valeur;
            }
        } catch (NumberFormatException e) {
            // Un même message couvre les champs vides, non numériques et hors limites.
        }
        throw new IllegalArgumentException("La largeur et la hauteur doivent être des entiers strictement positifs.");
    }

    /** Point d'entrée : Swing est initialisé sur son thread dédié. */
    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> {
            // Swing exige que la création et les mutations graphiques aient lieu sur l'EDT.
            // Le contrôleur est ensuite injecté dans la vue au démarrage.
            Fenetre fenetre = new Fenetre(new Controller());
            fenetre.setVisible(true);
        });
    }
}
