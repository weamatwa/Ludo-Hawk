package View.skybound.app;

import View.skybound.art.ArtKit;
import javafx.scene.paint.Color;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The style sheet of the Skybound screens, built from the design tokens so day, night, high contrast and UI scale all
 * come from one place. Loaded as a data URI: no resource files to ship. Every control is restyled; no default Java
 * look shows anywhere.
 */
public final class Styles {

    private Styles() {
    }

    public static String css(ArtKit.Palette p, ViewSettings s) {
        double k = s.uiScale();
        boolean night = s.mode() == ArtKit.Mode.NIGHT;
        String text = rgb(s.highContrast() ? (night ? Color.WHITE : Color.web("#050B16")) : p.text());
        String muted = rgb(s.highContrast() ? p.text() : p.mutedText());
        String gold = rgb(p.gold());
        String glass = rgba(p.glass(), s.highContrast() ? 0.97 : 0.86);
        String navy = night ? "#E9D7A8" : "#101B30";
        String onNavy = night ? "#101B30" : "#F5F0E5";
        String line = rgba(p.gold(), 0.55);
        String hover = rgba(p.gold(), 0.16);
        return hoverLight(p.gold(), navy) + store(p, s, navy, onNavy) + """
                .root { -fx-font-family: "Segoe UI"; -fx-font-size: %1$.1fpx; -fx-text-fill: %2$s; }
                .label { -fx-text-fill: %2$s; }
                .muted { -fx-text-fill: %3$s; }
                .display { -fx-font-family: "Georgia"; }
                .h1 { -fx-font-family: "Georgia"; -fx-font-size: %4$.1fpx; }
                .h2 { -fx-font-family: "Georgia"; -fx-font-size: %5$.1fpx; }
                .h3 { -fx-font-family: "Georgia"; -fx-font-size: %6$.1fpx; }
                .small { -fx-font-size: %7$.1fpx; }
                .caps { -fx-font-size: %7$.1fpx; -fx-text-fill: %3$s; }
                .glass { -fx-background-color: %8$s; -fx-background-radius: %9$.0f;
                         -fx-border-color: %10$s; -fx-border-radius: %9$.0f; -fx-border-width: 1;
                         -fx-effect: dropshadow(gaussian, rgba(6,17,36,0.16), 28, 0, 0, 10); }
                .card { -fx-background-color: %19$s; -fx-background-radius: %9$.0f;
                        -fx-border-color: %10$s; -fx-border-radius: %9$.0f; -fx-border-width: 1;
                        -fx-effect: dropshadow(gaussian, rgba(6,17,36,0.20), 30, 0, 0, 12); }
                .menu-item { -fx-background-color: transparent; -fx-text-fill: %2$s; -fx-font-family: "Georgia";
                             -fx-font-size: %5$.1fpx; -fx-padding: %11$.0f %12$.0f; -fx-background-radius: 30;
                             -fx-cursor: hand; }
                .menu-item:pressed { -fx-background-color: %10$s; }
                .menu-item:disabled { -fx-opacity: 0.38; }
                .link { -fx-background-color: transparent; -fx-text-fill: %2$s; -fx-opacity: 0.78; -fx-font-size: %7$.1fpx;
                        -fx-padding: 4 10; -fx-cursor: hand; -fx-background-radius: 14; }
                .primary { -fx-background-color: %14$s; -fx-text-fill: %15$s; -fx-font-family: "Georgia";
                           -fx-font-size: %6$.1fpx; -fx-padding: %11$.0f %16$.0f; -fx-background-radius: 40;
                           -fx-cursor: hand; -fx-effect: dropshadow(gaussian, rgba(6,17,36,0.22), 12, 0, 0, 4); }
                .primary:pressed { -fx-background-color: derive(%14$s, -12%%); }
                .primary:disabled { -fx-opacity: 0.35; }
                .quiet { -fx-background-color: transparent; -fx-text-fill: %2$s; -fx-font-size: %1$.1fpx;
                         -fx-padding: %11$.0f %12$.0f; -fx-background-radius: 30; -fx-border-color: %10$s;
                         -fx-border-radius: 30; -fx-cursor: hand; }
                .small-quiet { -fx-background-color: transparent; -fx-text-fill: %2$s; -fx-font-size: %7$.1fpx;
                               -fx-padding: 3 12; -fx-background-radius: 20; -fx-border-color: %10$s;
                               -fx-border-radius: 20; -fx-cursor: hand; }
                .quiet:disabled { -fx-opacity: 0.35; }
                .chip { -fx-background-color: transparent; -fx-text-fill: %3$s; -fx-padding: 6 14;
                        -fx-background-radius: 20; -fx-cursor: hand; -fx-font-size: %1$.1fpx; }
                .chip:hover, .chip:focused { -fx-text-fill: %2$s; }
                .chip.on { -fx-text-fill: %2$s; -fx-background-color: %8$s; -fx-border-color: %17$s;
                           -fx-border-radius: 20; }
                .answer { -fx-background-color: %13$s; -fx-text-fill: %2$s; -fx-font-size: %18$.1fpx;
                          -fx-padding: %11$.0f %12$.0f; -fx-background-radius: 16; -fx-alignment: center-right;
                          -fx-cursor: hand; -fx-border-color: transparent; -fx-border-radius: 16; }
                .answer.right { -fx-background-color: rgba(8,118,94,0.20); -fx-border-color: #08765E; }
                .answer.wrong { -fx-background-color: rgba(164,50,73,0.16); -fx-border-color: #A43249; }
                .tile { -fx-background-color: %13$s; -fx-text-fill: %2$s; -fx-padding: %11$.0f 12; -fx-background-radius: 16;
                        -fx-border-color: transparent; -fx-border-radius: 16; -fx-border-width: 2; -fx-cursor: hand; }
                .tile.on { -fx-background-color: %19$s; -fx-border-color: %17$s; }
                .coins { -fx-background-color: %8$s; -fx-background-radius: 30; -fx-border-color: %10$s;
                         -fx-border-radius: 30; -fx-padding: 6 16 6 12; -fx-cursor: hand; }
                .icon { -fx-background-color: transparent; -fx-padding: 9; -fx-background-radius: 20; -fx-cursor: hand; }
                .glyph { -fx-fill: %2$s; }
                .badge { -fx-text-fill: %3$s; -fx-font-size: %7$.1fpx; -fx-border-color: %10$s; -fx-border-radius: 9;
                         -fx-padding: 0 7; }
                .tooltip { -fx-background-color: %14$s; -fx-text-fill: %15$s; -fx-font-size: %7$.1fpx;
                           -fx-background-radius: 10; -fx-padding: 6 11; }
                .answer.on { -fx-border-color: %17$s; }
                .insight { -fx-background-color: %13$s; -fx-background-radius: 16; -fx-border-color: %10$s;
                           -fx-border-radius: 16; }
                .good { -fx-text-fill: %20$s; -fx-font-weight: bold; }
                .bad { -fx-text-fill: %21$s; -fx-font-weight: bold; }
                .text-field { -fx-background-color: %13$s; -fx-text-fill: %2$s; -fx-background-radius: 12;
                              -fx-border-color: transparent; -fx-border-radius: 12; -fx-padding: 8 12;
                              -fx-prompt-text-fill: %3$s; -fx-highlight-fill: %17$s; }
                .text-field:focused, .text-area:focused { -fx-border-color: %17$s; }
                .text-area { -fx-background-color: %13$s; -fx-text-fill: %2$s; -fx-background-radius: 12;
                             -fx-border-color: transparent; -fx-border-radius: 12; -fx-padding: 4 4;
                             -fx-highlight-fill: %17$s; }
                .text-area .content { -fx-background-color: transparent; -fx-padding: 3 9; }
                .text-area .scroll-bar { -fx-pref-width: 0; -fx-pref-height: 0; }
                .level { -fx-font-size: %7$.1fpx; -fx-font-weight: bold; -fx-text-fill: white; -fx-padding: 2 10;
                         -fx-background-radius: 12; }
                .level.easy { -fx-background-color: #1F7A40; }
                .level.medium { -fx-background-color: #F2C230; -fx-text-fill: #101B30; }
                .level.hard { -fx-background-color: #C62F2F; }
                .mark { -fx-background-color: %13$s; -fx-text-fill: %3$s; -fx-font-size: %1$.1fpx; -fx-pref-width: %22$.0f;
                        -fx-pref-height: %22$.0f; -fx-padding: 0; -fx-background-radius: 40; -fx-border-radius: 40;
                        -fx-border-color: %10$s; -fx-cursor: hand; }
                .mark:focused, .mark:hover { -fx-border-color: %17$s; }
                .mark.on { -fx-background-color: #08765E; -fx-text-fill: white; -fx-border-color: #08765E;
                           -fx-font-weight: bold; }
                .bubble { -fx-background-color: %8$s; -fx-background-radius: 14; -fx-padding: 6 12;
                          -fx-border-color: %10$s; -fx-border-radius: 14;
                          -fx-font-family: "Georgia"; -fx-font-style: italic; }
                .scroll-pane, .scroll-pane > .viewport { -fx-background-color: transparent; }
                .scroll-bar { -fx-background-color: transparent; -fx-pref-width: 8; }
                .scroll-bar .thumb { -fx-background-color: %10$s; -fx-background-radius: 4; }
                .scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-padding: 0; }
                .scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-shape: " "; -fx-padding: 0; }
                .slider .track { -fx-background-color: %13$s; -fx-background-radius: 3; }
                .slider .thumb { -fx-background-color: %17$s; -fx-background-radius: 10; }
                """.formatted(15 * k, text, muted, 54 * k, 30 * k, 21 * k, 12.5 * k, glass, 24 * k, line,
                8 * k, 20 * k, hover, navy, onNavy, 30 * k, gold, 17 * k, rgba(p.glass(), 0.975),
                night ? "#7FD6BD" : "#08765E", night ? "#F29BAD" : "#A43249", 32 * k);
    }

    /** The steps of the hover light that {@link Ui#button} fades through, and the small press of every button. */
    private static String hoverLight(Color gold, String navy) {
        StringBuilder css = new StringBuilder();
        for (int i = 1; i <= Ui.LIGHT_STEPS; i++) {
            double k = (double) i / Ui.LIGHT_STEPS;
            String wash = rgba(gold, 0.16 * k);
            css.append(String.format(java.util.Locale.ROOT, """
                    .menu-item:light%1$d, .icon:light%1$d, .link:light%1$d, .quiet:light%1$d, .small-quiet:light%1$d, .chip:light%1$d { -fx-background-color: %2$s; }
                    .primary:light%1$d { -fx-background-color: derive(%3$s, %4$.0f%%); }
                    .answer:light%1$d, .coins:light%1$d { -fx-border-color: %5$s; }
                    .tile:light%1$d, .tile.on:light%1$d { -fx-background-color: %6$s; }
                    """, i, wash, navy, 18 * k, rgba(gold, k), rgba(gold, 0.16 + 0.2 * k)));
        }
        return css + """
                .menu-item, .quiet, .primary, .answer, .tile, .store-tile { transition: -fx-scale-x 90ms ease-out, -fx-scale-y 90ms ease-out; }
                .menu-item:pressed, .quiet:pressed, .primary:pressed, .answer:pressed, .tile:pressed, .store-tile:pressed { -fx-scale-x: 0.975; -fx-scale-y: 0.975; }
                """;
    }

    /** The store: its cards, badges, coins and the list of names. */
    private static String store(ArtKit.Palette p, ViewSettings s, String navy, String onNavy) {
        double k = s.uiScale();
        boolean night = s.mode() == ArtKit.Mode.NIGHT;
        return String.format(java.util.Locale.ROOT, """
                .store-tile { -fx-background-color: %1$s; -fx-background-radius: %2$.0f; -fx-border-radius: %2$.0f;
                        -fx-border-color: %3$s; -fx-border-width: 1; -fx-border-insets: 1; -fx-cursor: hand; }
                .store-tile:hover { -fx-background-color: %4$s; }
                .store-tile.on { -fx-background-color: %4$s; -fx-border-color: %5$s; -fx-border-width: 2; -fx-border-insets: 0; }
                .store-tile:focused, .store-tile.on:focused, .tile:focused, .tile.on:focused { -fx-border-color: %6$s; -fx-border-width: 3; -fx-border-insets: -1; }
                .tile-name { -fx-font-size: %7$.1fpx; -fx-font-weight: bold; }
                .sum { -fx-font-size: %16$.1fpx; -fx-font-weight: bold; }
                .stand { -fx-font-size: %8$.1fpx; -fx-font-weight: bold; -fx-padding: 2 9; -fx-background-radius: 20;
                         -fx-border-radius: 20; -fx-border-color: %3$s; }
                .stand.worn { -fx-background-color: %6$s; -fx-text-fill: %9$s; -fx-border-color: transparent; }
                .stand.worn .glyph { -fx-fill: %9$s; }
                .purse { -fx-background-color: %10$s; -fx-background-radius: 40; -fx-border-color: %5$s;
                         -fx-border-radius: 40; }
                .coin { -fx-pref-width: %11$.0f; -fx-pref-height: %11$.0f; -fx-background-radius: 40;
                        -fx-background-color: #8A5F1C, linear-gradient(to bottom, #FFEDB0, #D79F37), #B27A22,
                            linear-gradient(to bottom, #F7D67E, #E3AE45);
                        -fx-background-insets: 0, 1, %12$.1f, %13$.1f; }
                .earn { -fx-background-color: %10$s; -fx-background-radius: 30; -fx-padding: %14$.0f %15$.0f; }
                .context-menu { -fx-background-color: %10$s; -fx-background-radius: 12; -fx-padding: 5;
                                -fx-border-color: %3$s; -fx-border-radius: 12; }
                .known-name { -fx-padding: 5 14; -fx-background-radius: 8; -fx-background-color: transparent; }
                .known-name:focused { -fx-background-color: %4$s; }
                """, night ? "rgba(255,255,255,0.05)" : "rgba(255,255,255,0.55)", 16 * k, rgba(p.gold(), 0.35),
                rgba(p.gold(), 0.20), rgb(p.gold()), navy, 15 * k, 12.5 * k, onNavy, rgba(p.glass(), 0.95), 18 * k,
                3.4 * k, 4.4 * k, 6 * k, 18 * k, 18 * k);
    }

    public static String dataUri(String css) {
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    static String rgb(Color c) {
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }

    static String rgba(Color c, double a) {
        return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)", (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255), a);
    }
}
