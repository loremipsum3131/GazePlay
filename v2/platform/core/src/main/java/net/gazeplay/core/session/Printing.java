package net.gazeplay.core.session;

import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Printing for {@link net.gazeplay.sdk.Caregiver#print}: the system's printers ({@link #SYSTEM}), or a scripted
 * printer in tests. The three steps run on the threads that keep the JavaFX thread free: looking up the printer
 * (which may take long with some print systems) and printing in the background, only the dialog on the JavaFX thread.
 */
public interface Printing {

    /** A job on the default printer, empty when there is none. Background thread. */
    Optional<Job> createJob();

    /** One print job. */
    interface Job {

        /**
         * Shows the system's print dialog over {@code owner}; true when the caregiver confirms. JavaFX thread, modal
         * (a nested event loop runs meanwhile).
         */
        boolean showDialog(Window owner);

        /**
         * Prints {@code image} on one page, scaled to fit the printable area with its proportions, and ends the job;
         * true when it was sent to the printer. Background thread: the picture is shown by a node of no scene.
         */
        boolean print(Image image);

        /** Gives the job up (dialog cancelled, game over). */
        void cancel();
    }

    /** The system's printers ({@link PrinterJob}). */
    Printing SYSTEM = () -> Optional.ofNullable(PrinterJob.createPrinterJob()).map(job -> new Job() {
        @Override
        public boolean showDialog(Window owner) {
            return job.showPrintDialog(owner);
        }

        @Override
        public boolean print(Image image) {
            PageLayout page = job.getJobSettings().getPageLayout();
            ImageView view = new ImageView(image);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            // Never larger than the page; a small picture is enlarged to the page too, as v1 did.
            view.setFitWidth(page.getPrintableWidth());
            view.setFitHeight(page.getPrintableHeight());
            if (job.printPage(page, view)) {
                return job.endJob();
            }
            job.cancelJob();
            return false;
        }

        @Override
        public void cancel() {
            job.cancelJob();
        }
    });
}
