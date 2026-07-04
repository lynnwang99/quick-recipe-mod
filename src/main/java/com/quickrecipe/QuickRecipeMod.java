package com.quickrecipe;

import com.quickrecipe.command.RecipeCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class QuickRecipeMod implements ModInitializer {
    public static final String MOD_ID = "quickrecipe";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        // 注册 /recipe 和 /usage 命令
        CommandRegistrationCallback.EVENT.register(RecipeCommand::register);
        LOGGER.info("Quick Recipe Mod loaded!");
    }
}
