package com._123Gurkensalat.recipeextractor;

import net.minecraftforge.client.ClientCommandHandler;

public class ClientProxy extends CommonProxy {

    @Override
    public void registerClientCommands() {
        ClientCommandHandler.instance.registerCommand(new CommandExtractRecipes());
    }
}
