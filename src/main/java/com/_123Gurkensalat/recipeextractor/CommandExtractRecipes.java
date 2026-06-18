package com._123Gurkensalat.recipeextractor;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import org.jetbrains.annotations.NotNull;

public class CommandExtractRecipes implements ICommand {

    @Override
    public String getCommandName() {
        return "extractRecipes";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/extractRecipes";
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        sender.addChatMessage(new ChatComponentText("Starting recipe dump..."));

        File saveLocation;
        if (args.length == 0) {
            saveLocation = RecipeExtractor.configDir;
        } else {
            saveLocation = new File(args[0]);
        }

        try {
            RecipeExtractor.extractAll(saveLocation);
            sender.addChatMessage(new ChatComponentText("Recipes extracted to: " + saveLocation.getAbsolutePath()));
        } catch (Exception e) {
            sender.addChatMessage(new ChatComponentText("Error during recipe dump: " + e.getMessage()));
            e.printStackTrace();
        }
    }

    @Override
    public List<String> getCommandAliases() {
        return new ArrayList<>();
    }

    /**
     * Returns true if the given command sender is allowed to use this command.
     */
    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    /**
     * Adds the strings available in this command to the given list of tab completion options.
     */
    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        return new ArrayList<>();
    }

    /**
     * Return whether the specified command parameter index is a username parameter.
     */
    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        return false;
    }

    @Override
    public int compareTo(@NotNull Object o) {
        return 0;
    }
}
