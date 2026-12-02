package vue;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;

import metier.CopieTraits;

/** Transferable exposant des traits vectoriels et leur rendu image. */
class ContenuPressePapiers implements Transferable
{
    /** Type privé de presse-papiers utilisé pour conserver les formes vectorielles. */
    static final DataFlavor FORMAT_TRAITS = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType
            + ";class=" + CopieTraits.class.getName(), "Traits du dessin");

    /** Image standard; null lorsque le contenu original est vectoriel. */
    private final BufferedImage image;

    /** Copie vectorielle; null lorsque le contenu original est une image. */
    private final CopieTraits traits;

    /** Construit un transfert qui annonce uniquement imageFlavor. */
    ContenuPressePapiers(BufferedImage image)
    {
        this.image = image;
        this.traits = null;
    }

    /** Construit un transfert qui annonce le format vectoriel et une image de secours. */
    ContenuPressePapiers(CopieTraits traits)
    {
        this.image = null;
        this.traits = traits;
    }

    /** Liste les formats dans l'ordre de préférence pour le collage. */
    @Override
    public DataFlavor[] getTransferDataFlavors()
    {
        return traits == null ? new DataFlavor[] {DataFlavor.imageFlavor}
                : new DataFlavor[] {FORMAT_TRAITS, DataFlavor.imageFlavor};
    }

    /** Vérifie si le consommateur peut demander le format indiqué. */
    @Override
    public boolean isDataFlavorSupported(DataFlavor format)
    {
        return DataFlavor.imageFlavor.equals(format) || (traits != null && FORMAT_TRAITS.equals(format));
    }

    /** Fournit les traits originaux ou leur rendu bitmap selon le format demandé. */
    @Override
    public Object getTransferData(DataFlavor format) throws UnsupportedFlavorException
    {
        // Le contrat Transferable impose cette exception pour un format inconnu.
        if (!isDataFlavorSupported(format))
            throw new UnsupportedFlavorException(format);
        if (FORMAT_TRAITS.equals(format))
            return traits;
        // Un consommateur externe reçoit toujours une BufferedImage compatible.
        return traits == null ? image : traits.creerImage();
    }
}