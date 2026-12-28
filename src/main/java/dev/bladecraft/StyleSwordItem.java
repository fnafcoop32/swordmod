package dev.bladecraft;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

public class StyleSwordItem extends SwordItem {
    public static final String GROUND_SLAM = "ground_slam";
    public static final String DASH_STRIKE = "dash_strike";
    public static final String KATANA_IAI_CUT = "katana_iai_cut";
    public static final String SHORTSWORD_COUNTERSTEP = "shortsword_counterstep";
    public static final String LONGSWORD_RISING_CUT = "longsword_rising_cut";
    public static final String ZANGETSU_WEIGHTED_CUT = "zangetsu_weighted_cut";
    public static final String RAPIER_PRECISE_LUNGE = "rapier_precise_lunge";
    public static final String TWINBLADES_CROSS_CUT = "twinblades_cross_cut";
    private static final String GRIP_KEY = "bladecraft_two_handed";
    private final String style;
    private final boolean twoHanded, dual;

    public StyleSwordItem(String style, Tier tier, Properties props, boolean twoHanded, boolean dual) {
        super(tier, props);
        this.style = style;
        this.twoHanded = twoHanded;
        this.dual = dual;
    }
    public Styles.Style style() { return Styles.get(style); }
    public String styleId() { return style; }
    /** Начальный хват типа оружия. */
    public boolean isTwoHanded() { return twoHanded; }
    public boolean isTwoHanded(ItemStack stack) {
        if (dual) return false;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(GRIP_KEY) ? tag.getBoolean(GRIP_KEY) : twoHanded;
    }
    public void setTwoHanded(ItemStack stack, boolean value) {
        if (dual) return;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (value == twoHanded) tag.remove(GRIP_KEY); else tag.putBoolean(GRIP_KEY, value);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    public boolean isDual() { return dual; }
    public boolean bothHands() { return twoHanded || dual; }
    public boolean bothHands(ItemStack stack) { return isTwoHanded(stack) || dual; }
    public String ability(ItemStack stack, int slot) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getString("bladecraft_ability_" + (slot + 1));
    }
    public boolean hasAbility(ItemStack stack, String id) {
        return !id.isEmpty() && (ability(stack, 0).equals(id) || ability(stack, 1).equals(id));
    }
    public boolean canAddAbility(ItemStack stack) {
        return ability(stack, 0).isEmpty() || ability(stack, 1).isEmpty();
    }
    public boolean canAddAbility(ItemStack stack, String id) {
        return !hasAbility(stack, id) && canAddAbility(stack);
    }
    public boolean addAbility(ItemStack stack, String id) {
        if (!canAddAbility(stack, id)) return false;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (int i = 1; i <= 2; i++) {
            String key = "bladecraft_ability_" + i;
            if (tag.getString(key).isEmpty()) {
                tag.putString(key, id);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                return true;
            }
        }
        return false;
    }
    /** Катана и длинный меч убираются в ножны / на спину, пока их не достали. */
    public boolean sheathes() { return !style().carry().mode().equals("hand"); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!isTwoHanded(player.getItemInHand(hand))) return super.use(level, player, hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return isTwoHanded(stack) ? UseAnim.BLOCK : super.getUseAnimation(stack); }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return isTwoHanded(stack) ? 72000 : super.getUseDuration(stack, entity); }
    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return (isTwoHanded(stack) && ability == ItemAbilities.SHIELD_BLOCK) || super.canPerformAction(stack, ability);
    }
}
