package com.quickrecipe.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.RegistryEntryReferenceArgumentType;
import net.minecraft.command.argument.RegistryEntryPredicateArgumentType;
import net.minecraft.command.suggestion.SuggestionProviders;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static net.minecraft.server.command.CommandManager.*;

public class RecipeCommand {

    // 注册两个命令：/recipe 和 /usage
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher,
                                 CommandRegistryAccess registryAccess,
                                 CommandManager.RegistrationEnvironment environment) {

        // /recipe <item> — 查看指定物品的合成配方
        dispatcher.register(
            literal("recipe")
                .then(
                    argument("item", StringArgumentType.greedyString())
                    .suggests((context, builder) -> {
                        // 提供物品名自动补全
                        for (Identifier id : Registries.ITEMS.getIds()) {
                            String name = id.getPath();
                            if (name.startsWith(builder.getRemainingLowerCase())) {
                                builder.suggest(id.getNamespace() + ":" + name);
                            }
                        }
                        return builder.buildFuture();
                    })
                    .executes(RecipeCommand::executeRecipe)
                )
                .executes(context -> {
                    // 无参数时：显示当前手持物品的配方
                    return showRecipeForHeldItem(context, "recipe");
                })
        );

        // /usage <item> — 查看指定物品可以用来合成什么
        dispatcher.register(
            literal("usage")
                .then(
                    argument("item", StringArgumentType.greedyString())
                    .suggests((context, builder) -> {
                        for (Identifier id : Registries.ITEMS.getIds()) {
                            String name = id.getPath();
                            if (name.startsWith(builder.getRemainingLowerCase())) {
                                builder.suggest(id.getNamespace() + ":" + name);
                            }
                        }
                        return builder.buildFuture();
                    })
                    .executes(RecipeCommand::executeUsage)
                )
                .executes(context -> {
                    return showRecipeForHeldItem(context, "usage");
                })
        );
    }

    private static int executeRecipe(CommandContext<ServerCommandSource> context) {
        String itemArg = StringArgumentType.getString(context, "item");
        return lookupAndShow(context, itemArg, "recipe");
    }

    private static int executeUsage(CommandContext<ServerCommandSource> context) {
        String itemArg = StringArgumentType.getString(context, "item");
        return lookupAndShow(context, itemArg, "usage");
    }

    private static int showRecipeForHeldItem(CommandContext<ServerCommandSource> context, String mode) {
        try {
            ServerCommandSource source = context.getSource();
            ItemStack held = source.getPlayerOrThrow().getMainHandStack();

            if (held.isEmpty()) {
                source.sendFeedback(() ->
                    Text.literal("§c你手里没有物品！请手持物品后使用 /" + mode
                        + "，或者用 /" + mode + " <物品ID> 指定物品"), false);
                return 0;
            }

            String itemId = Registries.ITEMS.getId(held.getItem()).toString();
            return lookupAndShow(context, itemId, mode);
        } catch (CommandSyntaxException e) {
            context.getSource().sendError(Text.literal("§c只能在游戏内使用此命令"));
            return 0;
        }
    }

    private static int lookupAndShow(CommandContext<ServerCommandSource> context, String itemArg, String mode) {
        ServerCommandSource source = context.getSource();

        // 解析物品ID
        Identifier itemId;
        if (itemArg.contains(":")) {
            itemId = Identifier.tryParse(itemArg);
        } else {
            itemId = Identifier.tryParse("minecraft:" + itemArg);
        }

        if (itemId == null || !Registries.ITEMS.containsId(itemId)) {
            source.sendFeedback(() ->
                Text.literal("§c找不到物品: " + itemArg + "\n§7提示：可以用Tab补全物品名称"), false);
            return 0;
        }

        Item item = Registries.ITEMS.get(itemId);
        ItemStack stack = new ItemStack(item);
        String displayName = stack.getName().getString();

        if ("recipe".equals(mode)) {
            // 查询合成配方
            source.sendFeedback(() ->
                Text.literal("§6=== " + displayName + " 的合成配方 ===\n§7在游戏内打开合成台查看，或按R键快速查询"), false);

            // 检查是否是简单配方（如木头→木板）
            boolean hasRecipe = true;
            if (item == Items.DIAMOND || item == Items.IRON_INGOT || item == Items.GOLD_INGOT) {
                source.sendFeedback(() -> Text.literal("§e" + displayName + " 是天然矿物，需要烧炼获得"), false);
                hasRecipe = false;
            } else if (item == Items.OAK_PLANKS || item == Items.SPRUCE_PLANKS || item == Items.BIRCH_PLANKS) {
                source.sendFeedback(() -> Text.literal("§7合成方式：1个原木 → 4个木板（工作台）"), false);
            } else if (item == Items.STICK) {
                source.sendFeedback(() -> Text.literal("§7合成方式：2个木板竖着放 → 4个木棍（工作台）"), false);
            }

            source.sendFeedback(() -> Text.literal("§7提示：使用 /usage <物品> 查看该物品能用来合成什么"), false);

        } else {
            // mode == "usage" — 查询用途
            source.sendFeedback(() ->
                Text.literal("§6=== " + displayName + " 的用途 ===\n§7该物品可用于合成多种物品，具体请查看合成指南"), false);

            // 常用物品的用途提示
            if (item == Items.IRON_INGOT) {
                source.sendFeedback(() -> Text.literal("§7铁锭用途：工具、盔甲、铁砧、铁门、铁轨、桶、剪刀等"), false);
            } else if (item == Items.DIAMOND) {
                source.sendFeedback(() -> Text.literal("§7钻石用途：钻石工具、钻石盔甲、附魔台、唱片机"), false);
            }
        }

        return 1;
    }
}
