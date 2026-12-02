package metier;

import java.awt.Color;
import java.awt.Shape;
import java.awt.geom.Area;

/** Valeur en lecture représentant une forme colorée. */
public final class Trait
{
    /** Surface vectorielle remplie qui représente le trait. */
    Area forme;

    /** Couleur choisie au moment de la création du trait. */
    final Color couleur;

    /** Copie la forme afin que l'appelant ne conserve aucun accès mutable. */
    Trait(Area forme, Color couleur)
    {
        this.forme = new Area(forme);
        this.couleur = couleur;
    }

    /** Retourne une copie de la forme pour le rendu. */
    public Shape getForme() { return new Area(forme); }

    /** Retourne la couleur du trait. */
    public Color getCouleur() { return couleur; }

    /** Produit une copie autonome utilisée par le rendu et le presse-papiers. */
    Trait copier() { return new Trait(forme, couleur); }
}