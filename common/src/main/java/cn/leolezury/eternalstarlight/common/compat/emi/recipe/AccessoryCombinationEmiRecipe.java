package cn.leolezury.eternalstarlight.common.compat.emi.recipe;

import cn.leolezury.eternalstarlight.common.EternalStarlight;
import cn.leolezury.eternalstarlight.common.util.ESAccessoryUtil;
import dev.emi.emi.api.recipe.EmiPatternCraftingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.GeneratedSlotWidget;
import dev.emi.emi.api.widget.SlotWidget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.Random;

public class AccessoryCombinationEmiRecipe extends EmiPatternCraftingRecipe {
	private final Item accessory;
	private final List<Item> targets;

	public AccessoryCombinationEmiRecipe(Item accessory) {
		super(
			List.of(EmiStack.of(accessory), EmiIngredient.of(ESAccessoryUtil.getCombinationTargets(accessory.getDefaultInstance()).stream().<EmiIngredient>map(EmiStack::of).toList())),
			EmiStack.of(firstResult(accessory)),
			syntheticId(accessory)
		);
		this.accessory = accessory;
		this.targets = ESAccessoryUtil.getCombinationTargets(accessory.getDefaultInstance()).stream().toList();
	}

	private static ResourceLocation syntheticId(Item item) {
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
		return EternalStarlight.id("/accessory_combination/" + itemId.getNamespace() + "/" + itemId.getPath());
	}

	@Override
	public SlotWidget getInputWidget(int slot, int x, int y) {
		if (slot == 0) {
			return new SlotWidget(EmiStack.of(this.accessory), x, y);
		}
		if (slot == 1) {
			return new GeneratedSlotWidget(random -> EmiStack.of(target(random)), this.unique, x, y);
		}
		return new SlotWidget(EmiStack.EMPTY, x, y);
	}

	@Override
	public SlotWidget getOutputWidget(int x, int y) {
		return new GeneratedSlotWidget(random -> {
			ItemStack target = target(random);
			return target.isEmpty() ? EmiStack.EMPTY : EmiStack.of(ESAccessoryUtil.copyAndApplyAccessory(target, this.accessory.getDefaultInstance()));
		}, this.unique, x, y);
	}

	// both generated slots use this recipe's seed, so the cycling equipment and the result always match
	private ItemStack target(Random random) {
		return this.targets.isEmpty() ? ItemStack.EMPTY : this.targets.get(random.nextInt(this.targets.size())).getDefaultInstance();
	}

	private static ItemStack firstResult(Item accessory) {
		Optional<Item> first = ESAccessoryUtil.getCombinationTargets(accessory.getDefaultInstance()).stream().findFirst();
		return first.isEmpty() ? ItemStack.EMPTY : ESAccessoryUtil.copyAndApplyAccessory(first.get().getDefaultInstance(), accessory.getDefaultInstance());
	}
}
