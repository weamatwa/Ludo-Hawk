package View.skybound.app;

import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;

import java.util.function.DoubleSupplier;

/** As high as its content, up to a limit; only beyond that does it scroll. */
public final class FitScroll extends ScrollPane {

    private final Region content;
    private final DoubleSupplier limit;

    public FitScroll(Region content, DoubleSupplier limit) {
        super(content);
        this.content = content;
        this.limit = limit;
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setFocusTraversable(false);
        setMinHeight(0);
        content.heightProperty().addListener((o, was, is) -> requestLayout());
    }

    @Override
    protected double computePrefHeight(double width) {
        double w = width > 0 ? width : getWidth() > 0 ? getWidth() : -1;
        // while it has to scroll, the bar takes a little of the width
        double all = Math.ceil(content.prefHeight(w)) + 2;
        return Math.min(all, Math.max(120, limit.getAsDouble()));
    }

    /** Shows the end of the content, once it has been laid out. */
    public void toEnd() {
        applyCss();
        layout();
        setVvalue(1);
    }
}
