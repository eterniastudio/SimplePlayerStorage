package net.axther.simpleplayerstorage.api;

import net.minecraft.world.item.ItemStack;

@FunctionalInterface
public interface StorageRulePredicate {
    /** The stack is a defensive copy. The operand is the text following the registered predicate identifier. */
    boolean matches(ItemStack stack, String operand);
}
