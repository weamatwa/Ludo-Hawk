package View.skybound.art;

import java.util.List;
import javafx.scene.paint.Color;

import static View.skybound.art.SkyboundArt.hex;

/**
 * The colours of one board theme in one mode. The setting of day or night stays the player's: every theme has a bright
 * sky for dark text and a dark sky for light text, so all words keep their contrast. The squares, signs and players'
 * colours are not here, because no theme changes them. The usual look has no scenery (null).
 *
 * @param theme "sunset", "frost" or "stars"
 * @param night whether this is the theme's night
 * @param sky the sky and its clouds
 * @param land the islands
 * @param light the light on the islands
 */
public record Scenery(String theme, boolean night, Sky sky, Land land, Light light) {

    /**
     * @param colors the sky from top to bottom
     * @param cloudLight clouds where the light meets them
     * @param cloudBase clouds in the shade
     * @param cloudShare how thick the clouds are, 0 to 1
     * @param glow the light around the sun or moon
     * @param glowShare how strong it is
     * @param x where the sun or moon stands, as a share of the width
     * @param y and of the height
     * @param evening the sky when someone comes near home
     * @param golden the sky of the last steps
     * @param warmth the light of the evening on the clouds
     * @param mist the mist under the islands, and the veil of the Hawk Cam
     */
    public record Sky(List<Color> colors, Color cloudLight, Color cloudBase, double cloudShare, Color glow,
                      double glowShare, double x, double y, List<Color> evening, List<Color> golden, Color warmth,
                      Color mist) { }

    /**
     * @param stone the tint of the marble on top
     * @param shine how much light the marble gives by itself
     * @param under the ring under the marble
     * @param rock the cliffs in the shade, then in the light
     * @param cap grass or snow at the rim, in the shade, then in the light
     * @param capShine how much light the rim gives by itself
     * @param water the waterfall, darkest and lightest
     * @param leaves the trees
     */
    record Land(Color stone, double shine, Color under, List<Color> rock, List<Color> cap, double capShine,
                List<Color> water, Color leaves) { }

    /**
     * The first three light the flat board's islands, the next three the 3D board's; {@code edge} is the sides of the
     * 3D board's tiles.
     */
    public record Light(Color sun, Color rim, Color ambient, Color groundSky, Color groundSun, Color groundBack,
                        Color edge) { }

    private static final Scenery[] ALL = {
        new Scenery("sunset", false,
                new Sky(colors("93A0DA FFCB9C E0A3A6"), hex("FFE8CC"), hex("BC93B4"), .86, hex("FFE0A4"), .95, .115, .55,
                        colors("9C93D0 FFAE7E C98A9C"), colors("A9A2CC FFD98A E8B070"), hex("FF8A5A"), hex("FFE3CC")),
                new Land(hex("FFEAD2"), .33, hex("D9A47C"), colors("4C2B2C F2B583"), colors("6E4A1E F0B44A"), 0,
                        colors("C98A6A FFE9CF"), hex("FFB05C")),
                new Light(hex("D2AC90"), hex("8A6A9A"), hex("74686C"), hex("665A5C"), hex("8E6E54"), hex("4A3850"),
                        hex("E8CBAA"))),
        new Scenery("sunset", true,
                new Sky(colors("151038 74405E 2A1A40"), hex("A0687E"), hex("2C1B42"), .5, hex("FF9A66"), .36, .115, .57,
                        colors("1A1240 7E424E 341E46"), colors("241848 8A5440 44284A"), hex("FF8A5A"), hex("C08AA0")),
                new Land(hex("E4D0C4"), .16, hex("8A6470"), colors("2E1C2C C98E72"), colors("4A3420 C98E48"), 0,
                        colors("8A5A70 E8B8A8"), hex("F0A468")),
                new Light(hex("E0B4A4"), hex("6A4468"), hex("33252F"), hex("332C36"), hex("5E5058"), hex("3A2440"),
                        hex("7A5C78"))),
        new Scenery("frost", false,
                new Sky(colors("8DB8DE F1F8FC B4CFE4"), hex("FFFFFF"), hex("A5C1DB"), .86, hex("FFFFFF"), .8, .055, .07,
                        colors("90AEDC F6CFD6 B9B4D2"), colors("9DBCE0 FFE6BE D6C6C2"), hex("F0A0B4"), hex("F4FAFF")),
                new Land(hex("EFF7FF"), .36, hex("B5CDE2"), colors("2A3C54 E4F0FA"), colors("C4D8EA FFFFFF"), .4,
                        colors("A8CDE8 F4FCFF"), hex("F4FCFF")),
                new Light(hex("BCC8D4"), hex("7FA3C4"), hex("6C7C92"), hex("5A636F"), hex("7C8086"), hex("3C4C62"),
                        hex("CFE0EC"))),
        new Scenery("frost", true,
                new Sky(colors("061224 24506A 122438"), hex("7394AC"), hex("13283F"), .5, hex("BFE6F2"), .34, .055, .07,
                        colors("0A1632 4E4A6C 1E2C4A"), colors("14264A 7A6250 343C54"), hex("E08AA0"), hex("A4D0E0")),
                new Land(hex("BCDCF6"), .17, hex("6E8CA6"), colors("16263C B4D2EA"), colors("7E9EBC E8F6FF"), .3,
                        colors("6FA6CC E0F6FF"), hex("D0ECF4")),
                new Light(hex("C6DCEA"), hex("3E6A7C"), hex("222E3A"), hex("223040"), hex("40586E"), hex("20404C"),
                        hex("6A88A4"))),
        new Scenery("stars", false,
                new Sky(colors("8597DE D5C4F0 9DA9E2"), hex("F0EAFF"), hex("99A2DA"), .74, hex("FFFFFF"), .72, .055, .07,
                        colors("8F96DC EDB4D4 A99CD6"), colors("A0A4DC FFDCA8 C4AEC8"), hex("C878C8"), hex("E4DCFF")),
                new Land(hex("ECE8FF"), .42, hex("9C98D0"), colors("23244E A6A6E8"), colors("2C5A86 8FE0EE"), .3,
                        colors("7C8CF0 E4E8FF"), hex("B4A4FF")),
                new Light(hex("B4AEDA"), hex("7A78C8"), hex("6A6A90"), hex("585872"), hex("74708E"), hex("40406E"),
                        hex("CCC8E8"))),
        new Scenery("stars", true,
                new Sky(colors("030716 1E2A66 0A1034"), hex("5E68AC"), hex("0C1236"), .4, hex("B4C4FF"), .42, .055, .07,
                        colors("060A24 4C2F72 141644"), colors("0E1238 74584E 2A2450"), hex("A060C8"), hex("7C8CE0")),
                new Land(hex("E2E2F6"), .24, hex("5C62A8"), colors("121432 7C80D8"), colors("1C4A78 7CE4F4"), .5,
                        colors("5468E0 C4D4FF"), hex("9C98FF")),
                new Light(hex("C4C8F4"), hex("4A4CA0"), hex("26284A"), hex("2A2C46"), hex("4E506E"), hex("30307C"),
                        hex("565EA4")))};

    /** The scenery of {@code theme}; null for the usual look and for any name that is no theme. */
    public static Scenery of(String theme, boolean night) {
        for (Scenery s : ALL) {
            if (s.theme.equals(theme) && s.night == night) {
                return s;
            }
        }
        return null;
    }

    private static List<Color> colors(String all) {
        return java.util.Arrays.stream(all.split(" ")).map(SkyboundArt::hex).toList();
    }
}
