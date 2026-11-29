package info.mandarini.busbooking;

/** Regole di dimensionamento del banner indipendenti dal framework Android. */
final class TripPresentation {
    private TripPresentation() { }

    static int bannerHeight(int availableWidth, int availableHeight,
                            int imageWidth, int imageHeight, int maximumHeight) {
        if (availableWidth <= 0 || availableHeight <= 0 || imageWidth <= 0
                || imageHeight <= 0 || maximumHeight <= 0) return 0;
        long naturalHeight = Math.round((double) availableWidth * imageHeight / imageWidth);
        // Su schermi bassi il banner non può sottrarre troppo spazio ai comandi.
        int viewportLimit = Math.max(1, Math.round(availableHeight * 0.26f));
        return (int) Math.max(1, Math.min(naturalHeight, Math.min(maximumHeight, viewportLimit)));
    }
}
