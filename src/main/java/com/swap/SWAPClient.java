package com.swap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

public class SWAPClient implements ClientModInitializer {

	/** Слот нагрудника в InventoryMenu: 0 - результат крафта, 1-4 - крафт, 5-8 - броня (6 = нагрудник). */
	private static final int CHEST_MENU_SLOT = 6;
	/** Основной инвентарь + хотбар в InventoryMenu: 9..44. */
	private static final int INV_START = 9;
	private static final int INV_END = 44;

	private static KeyMapping swapKey;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("swap", "main"));

		swapKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.swap.swap",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_R,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (swapKey.consumeClick()) {
				trySwap(client);
			}
		});
	}

	private static void trySwap(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.gameMode == null) return;
		// Не мешаем, если уже открыт какой-то экран (чат, контейнер и т.д.)
		if (client.screen != null) return;

		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);

		if (chest.is(Items.ELYTRA)) {
			swapWith(client, player, SWAPClient::isChestplate);
		} else if (isChestplate(chest)) {
			swapWith(client, player, SWAPClient::isUsableElytra);
		}
		// Слот пуст или там что-то иное - ничего не делаем
	}

	private static void swapWith(Minecraft client, LocalPlayer player, Predicate<ItemStack> filter) {
		InventoryMenu menu = player.inventoryMenu;

		int source = -1;
		for (int i = INV_START; i <= INV_END; i++) {
			ItemStack s = menu.getSlot(i).getItem();
			if (!s.isEmpty() && filter.test(s)) {
				source = i;
				break;
			}
		}
		if (source == -1) return; // нужного предмета нет - тихо выходим

		// "Открываем" инвентарь
		client.setScreen(new InventoryScreen(player));

		int id = menu.containerId;
		// 1) берём предмет из инвентаря на курсор
		client.gameMode.handleInventoryMouseClick(id, source, 0, ClickType.PICKUP, player);
		// 2) кладём в слот брони (старый предмет уходит на курсор)
		client.gameMode.handleInventoryMouseClick(id, CHEST_MENU_SLOT, 0, ClickType.PICKUP, player);
		// 3) то, что осталось на курсоре, возвращаем в исходный слот
		if (!menu.getCarried().isEmpty()) {
			client.gameMode.handleInventoryMouseClick(id, source, 0, ClickType.PICKUP, player);
		}

		// Закрываем инвентарь
		player.closeContainer();
	}

	private static boolean isChestplate(ItemStack stack) {
		if (stack.isEmpty() || stack.is(Items.ELYTRA)) return false;
		var eq = stack.get(DataComponents.EQUIPPABLE);
		return eq != null && eq.slot() == EquipmentSlot.CHEST;
	}

	private static boolean isUsableElytra(ItemStack stack) {
		// Сломанные элитры (остался 1 прочности) не летают - пропускаем
		return stack.is(Items.ELYTRA) && stack.getDamageValue() < stack.getMaxDamage() - 1;
	}
}
