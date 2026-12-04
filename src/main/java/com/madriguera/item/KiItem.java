package com.madriguera.item;

import com.madriguera.story.Duel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * El ki en la mano (solo mientras estas transformado; story/Duel te lo da y te lo quita). Clic derecho y soltar enseguida:
 * una rafaga. Mantenerlo pulsado y soltar: una onda, mas fuerte cuanto mas cargues. En el choque de ondas, cada clic empuja.
 */
public class KiItem extends Item {
    public KiItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        if (p instanceof ServerPlayer sp) {
            Duel.press(sp);
        }
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack stack, int left) {
        if (e instanceof ServerPlayer sp) {
            Duel.charging(sp, getUseDuration(stack, e) - left);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity e, int left) {
        if (e instanceof ServerPlayer sp) {
            Duel.release(sp, getUseDuration(stack, e) - left);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
