package dev.bladecraft;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

public class StyleSwordItem extends SwordItem {
    private final String style;
    public StyleSwordItem(String style, Tier tier, Properties props) {
        super(tier, props);
        this.style = style;
    }
    public Styles.Style style() { return Styles.get(style); }
    public String styleId() { return style; }
}
