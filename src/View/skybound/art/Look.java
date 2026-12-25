package View.skybound.art;

/**
 * How one player's things look. It never changes whose they are: colour and sign stay the player's.
 *
 * @param symbol on the pawns: feather, star, moon, shield, snowflake, flame, lightning, wings, eye, crown, or ""
 * @param capture what bursts when this player captures: feathers, ice, stars, embers, lightning, or ""
 * @param victory this player's celebration: fireworks, feathers, aurora, phoenix, or ""
 * @param frame around the name: gold, ice, stars, ember, leaves, or ""
 * @param title under the name, an English phrase of the interface like "Sky Captain", or ""
 */
public record Look(Style pawns, Style dice, Style trail, String symbol, String capture, String victory, String frame,
                   String title) {

    public enum Style { PLAIN, SKYBORN, ROYAL, FROZEN, CELESTIAL, EMBER, EMERALD }

    public static final Look PLAIN = new Look(Style.PLAIN, Style.PLAIN, Style.PLAIN);

    public Look(Style pawns, Style dice, Style trail) {
        this(pawns, dice, trail, "", "", "", "", "");
    }
}
