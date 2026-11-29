package cn.leolezury.eternalstarlight.common.compat.jei.extension;

import cn.leolezury.eternalstarlight.common.item.recipe.AccessoryCombinationRecipe;
import cn.leolezury.eternalstarlight.common.util.ESAccessoryUtil;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public class AccessoryCombinationExtension implements ICraftingCategoryExtension<AccessoryCombinationRecipe> {
	@Override
	public void setRecipe(RecipeHolder<AccessoryCombinationRecipe> recipeHolder, IRecipeLayoutBuilder builder, ICraftingGridHelper craftingGridHelper, IFocusGroup focuses) {
		Set<Item> accessories = ESAccessoryUtil.getAccessoryItems();
		ItemStack accessory = focusedAccessory(focuses, accessories);
		Set<Item> targets = ESAccessoryUtil.getCombinationTargets(accessory);

		craftingGridHelper.createAndSetInputs(builder, VanillaTypes.ITEM_STACK, List.of(List.of(accessory), stacks(targets)), 3, 3);
		builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(stacks(accessories));
		builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStacks(stacks(ESAccessoryUtil.getAllCombinationTargets()));

		craftingGridHelper.createAndSetOutputs(builder, List.of(firstResult(accessory, targets)));
	}

	@Override
	public void onDisplayedIngredientsUpdate(RecipeHolder<AccessoryCombinationRecipe> recipeHolder, List<IRecipeSlotDrawable> recipeSlots, IFocusGroup focuses) {
		List<IRecipeSlotDrawable> inputs = recipeSlots.stream()
			.filter(slot -> slot.getRole() == RecipeIngredientRole.INPUT)
			.toList();
		IRecipeSlotDrawable output = recipeSlots.stream()
			.filter(slot -> slot.getRole() == RecipeIngredientRole.OUTPUT)
			.findFirst()
			.orElse(null);
		if (inputs.size() < 2 || output == null) {
			return;
		}
		ItemStack accessory = inputs.get(0).getDisplayedItemStack().orElse(ItemStack.EMPTY);
		ItemStack equipment = inputs.get(1).getDisplayedItemStack().orElse(ItemStack.EMPTY);
		ItemStack result = ESAccessoryUtil.copyAndApplyAccessory(equipment, accessory);
		if (!result.isEmpty()) {
			output.createDisplayOverrides().addItemStack(result);
		}
	}

	private static ItemStack focusedAccessory(IFocusGroup focuses, Set<Item> accessories) {
		for (IFocus<ItemStack> focus : focuses.getItemStackFocuses().toList()) {
			ItemStack focused = focus.getTypedValue().getIngredient();
			for (Item accessory : accessories) {
				if (accessory == focused.getItem()) {
					return accessory.getDefaultInstance();
				}
			}
			for (Item accessory : accessories) {
				if (ESAccessoryUtil.getCombinationTargets(accessory.getDefaultInstance()).stream().anyMatch(target -> target == focused.getItem())) {
					return accessory.getDefaultInstance();
				}
			}
		}
		return accessories.stream().findFirst().map(Item::getDefaultInstance).orElse(ItemStack.EMPTY);
	}

	private static ItemStack firstResult(ItemStack accessory, Set<Item> targets) {
		Optional<Item> first = targets.stream().findFirst();
		return first.isEmpty() ? ItemStack.EMPTY : ESAccessoryUtil.copyAndApplyAccessory(first.get().getDefaultInstance(), accessory);
	}

	private static List<ItemStack> stacks(Set<Item> items) {
		return items.stream().map(Item::getDefaultInstance).toList();
	}
}
