package com.enderdevelopment.transcendedsmiths;

import net.fabricmc.api.ModInitializer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.VillagerTrades.ItemListing;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Registers the "transcended" tier trades for Armorer, Weapon Smith and Tool Smith villagers.
 *
 * Every trade is a master (level 5) offer that sells fully enchanted netherite gear in
 * exchange for one stack (64) of emeralds PLUS the matching diamond version of the item.
 */
public class TranscendedSmiths implements ModInitializer {

    public static final String MOD_ID = "transcended_smiths";

    @Override
    public void onInitialize() {
        registerArmorerTrades();
        registerWeaponSmithTrades();
        registerToolSmithTrades();
    }

    private static void registerArmorerTrades() {
        Map<ItemStack, ItemStack> trades = Map.of(
                new ItemStack(Items.DIAMOND_HELMET), enchanted(Items.NETHERITE_HELMET,
                        Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.AQUA_AFFINITY, 1),
                new ItemStack(Items.DIAMOND_CHESTPLATE), enchanted(Items.NETHERITE_CHESTPLATE,
                        Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.THORNS, 3),
                new ItemStack(Items.DIAMOND_LEGGINGS), enchanted(Items.NETHERITE_LEGGINGS,
                        Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.SWIFT_SNEAK, 3),
                new ItemStack(Items.DIAMOND_BOOTS), enchanted(Items.NETHERITE_BOOTS,
                        Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.FEATHER_FALLING, 4,
                        Enchantments.SOUL_SPEED, 3)
        );
        for (Map.Entry<ItemStack, ItemStack> entry : trades.entrySet()) {
            TradeOfferHelper.registerVillagerOffers(VillagerProfession.ARMORER, 5, offers ->
                    offers.add(new TranscendedTrade(entry.getKey(), entry.getValue())));
        }
    }

    private static void registerWeaponSmithTrades() {
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.WEAPONSMITH, 5, offers -> {
            offers.add(new TranscendedTrade(new ItemStack(Items.DIAMOND_SWORD),
                    enchanted(Items.NETHERITE_SWORD,
                            Enchantments.SHARPNESS, 5, Enchantments.LOOTING, 3,
                            Enchantments.FIRE_ASPECT, 2, Enchantments.UNBREAKING, 3)));
            offers.add(new TranscendedTrade(new ItemStack(Items.DIAMOND_AXE),
                    enchanted(Items.NETHERITE_AXE,
                            Enchantments.SHARPNESS, 5, Enchantments.EFFICIENCY, 5,
                            Enchantments.UNBREAKING, 3)));
        });
    }

    private static void registerToolSmithTrades() {
        TradeOfferHelper.registerVillagerOffers(VillagerProfession.TOOLSMITH, 5, offers -> {
            offers.add(new TranscendedTrade(new ItemStack(Items.DIAMOND_PICKAXE),
                    enchanted(Items.NETHERITE_PICKAXE,
                            Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3,
                            Enchantments.FORTUNE, 3)));
            offers.add(new TranscendedTrade(new ItemStack(Items.DIAMOND_SHOVEL),
                    enchanted(Items.NETHERITE_SHOVEL,
                            Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3)));
            offers.add(new TranscendedTrade(new ItemStack(Items.DIAMOND_HOE),
                    enchanted(Items.NETHERITE_HOE,
                            Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3)));
        });
    }

    /** Builds an ItemStack with the given enchantments applied at their given levels. */
    private static ItemStack enchanted(net.minecraft.world.item.Item item, Object... enchantmentLevels) {
        ItemStack stack = new ItemStack(item);
        ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        for (int i = 0; i + 1 < enchantmentLevels.length; i += 2) {
            @SuppressWarnings("unchecked")
            ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) enchantmentLevels[i];
            int level = (int) enchantmentLevels[i + 1];
            Holder<Enchantment> holder = lookupEnchantment(key);
            if (holder != null) {
                mut.set(holder, level);
            }
        }
        stack.set(DataComponents.ENCHANTMENTS, mut.toImmutable());
        return stack;
    }

    private static Holder<Enchantment> lookupEnchantment(ResourceKey<Enchantment> key) {
        ServerLevel level = CURRENT_LEVEL.get();
        if (level == null) {
            return null;
        }
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    /** Thread-local of the server level passed to getOffer, used for enchantment lookups. */
    private static final ThreadLocal<ServerLevel> CURRENT_LEVEL = new ThreadLocal<>();

    /**
     * A trade listing: costs one stack of emeralds plus the diamond item,
     * and sells the enchanted netherite result.
     */
    private static final class TranscendedTrade implements ItemListing {
        private final ItemStack diamondInput;
        private final ItemStack result;

        TranscendedTrade(ItemStack diamondInput, ItemStack result) {
            this.diamondInput = diamondInput;
            this.result = result;
        }

        @Override
        public MerchantOffer getOffer(ServerLevel level, Entity trader, net.minecraft.util.RandomSource random) {
            CURRENT_LEVEL.set(level);
            try {
                ItemStack offer = result.copy();
                ItemCost emeralds = new ItemCost(Items.EMERALD, 64);
                ItemCost diamond = new ItemCost(diamondInput.getItem(), diamondInput.getCount());
                return new MerchantOffer(emeralds, Optional.of(diamond), offer, 1, 1, 0.0f);
            } finally {
                CURRENT_LEVEL.remove();
            }
        }
    }
}
