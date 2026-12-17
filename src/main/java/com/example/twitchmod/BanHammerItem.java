package com.example.twitchmod;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Убивает с одного удара. Игроков в креативе и наблюдении не трогает. */
public class BanHammerItem extends Item {
    public BanHammerItem(Settings settings) { super(settings); }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean protectedPlayer = target instanceof PlayerEntity p && (p.isCreative() || p.isSpectator());
        if (!target.getWorld().isClient() && !protectedPlayer) target.kill();
        return true;
    }

    @Override
    public boolean hasGlint(ItemStack stack) { return true; }
}
