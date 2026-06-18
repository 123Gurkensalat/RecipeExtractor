package com._123Gurkensalat.recipeextractor;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.*;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.gson.GsonBuilder;

import akka.japi.Pair;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;

@Mod(
    modid = RecipeExtractor.MODID,
    version = Tags.VERSION,
    name = "RecipeExtractor",
    acceptedMinecraftVersions = "[1.7.10]")
public class RecipeExtractor {

    public static final String MODID = "recipeextractor";
    public static final Logger LOG = LogManager.getLogger(MODID);
    public static File configDir;

    @SidedProxy(
        clientSide = "com._123Gurkensalat.recipeextractor.ClientProxy",
        serverSide = "com._123Gurkensalat.recipeextractor.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        configDir = new File(event.getModConfigurationDirectory(), "recipecalculator");
        proxy.registerClientCommands();
    }

    public static void extractAll(File saveLocation) throws Exception {
        Set<Pair<Integer, Integer>> itemIdsInRecipes = new HashSet<>();

        // extract all recipes
        Map<String, List<Object>> jsonRecipes = new LinkedHashMap<>();
        extractCraftingRecipes(jsonRecipes, itemIdsInRecipes);
        extractFurnaceRecipes(jsonRecipes, itemIdsInRecipes);
        extractGTRecipes(jsonRecipes, itemIdsInRecipes);

        // extract all items
        Map<String, Object> jsonItems = new LinkedHashMap<>();
        getAndExtractItems(jsonItems, saveLocation, itemIdsInRecipes);

        // combine and write to file
        Map<String, Object> jsonAll = new LinkedHashMap<>();
        jsonAll.put("recipes", jsonRecipes);
        jsonAll.put("items", jsonItems);

        writeToJson(saveLocation, jsonAll);
    }

    // <editor-fold desc="Crafting Recipes...">
    private static void extractCraftingRecipes(Map<String, List<Object>> jsonRecipes,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<IRecipe> recipes = CraftingManager.getInstance()
            .getRecipeList();
        List<Object> json = new ArrayList<>();

        for (IRecipe recipe : recipes) {
            Map<String, Object> map = convertCraftingRecipe(recipe, itemIdsInRecipes);
            if (map != null) {
                json.add(map);
            }
        }

        jsonRecipes.put("crafting", json);
    }

    private static Map<String, Object> convertCraftingRecipe(IRecipe recipe,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        Map<String, Object> json = new LinkedHashMap<>();

        // Output
        ItemStack output = recipe.getRecipeOutput();
        if (output == null) return null;

        json.put("outputs", Collections.singletonList(stackToJson(output, itemIdsInRecipes)));

        // Inputs depend on recipe type
        if (recipe instanceof ShapedRecipes) {
            json.put("inputs", shapedToJson((ShapedRecipes) recipe, itemIdsInRecipes));
        } else if (recipe instanceof ShapelessRecipes) {
            json.put("inputs", shapelessToJson((ShapelessRecipes) recipe, itemIdsInRecipes));
        } else if (recipe instanceof ShapedOreRecipe) {
            json.put("inputs", shapedOreToJson((ShapedOreRecipe) recipe, itemIdsInRecipes));
        } else if (recipe instanceof ShapelessOreRecipe) {
            json.put("inputs", shapelessOreToJson((ShapelessOreRecipe) recipe, itemIdsInRecipes));
        } else {
            return null; // Unknown recipe type
        }

        return json;
    }

    private static Map<String, Object> stackToJson(ItemStack stack, Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        Map<String, Object> json = new LinkedHashMap<>();

        int meta = stack.getItemDamage();
        meta = meta == OreDictionary.WILDCARD_VALUE ? 0 : meta; // 32767 matches any metadata -> use 0
        json.put("type", "item");
        json.put("id", Item.getIdFromItem(stack.getItem()));
        json.put("amount", stack.stackSize);
        json.put("meta", meta);

        itemIdsInRecipes.add(new Pair<>(Item.getIdFromItem(stack.getItem()), meta));

        return json;
    }

    private static List<Map<String, Object>> shapedToJson(ShapedRecipes recipe,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<Map<String, Object>> list = new ArrayList<>();

        for (ItemStack stack : recipe.recipeItems) {
            if (stack != null) {
                list.add(stackToJson(stack, itemIdsInRecipes));
            }
        }

        return list;
    }

    private static List<Map<String, Object>> shapelessToJson(ShapelessRecipes recipe,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<Map<String, Object>> list = new ArrayList<>();

        for (ItemStack stack : recipe.recipeItems) {
            if (stack != null) {
                list.add(stackToJson(stack, itemIdsInRecipes));
            }
        }

        return list;
    }

    private static List<Map<String, Object>> shapedOreToJson(ShapedOreRecipe recipe,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<Map<String, Object>> list = new ArrayList<>();

        for (Object obj : recipe.getInput()) {
            if (obj instanceof ItemStack) {
                list.add(stackToJson((ItemStack) obj, itemIdsInRecipes));
            } else if (obj instanceof List<?>ores) {
                // Ore dictionary entry: pick first item
                if (!ores.isEmpty() && ores.get(0) instanceof ItemStack) {
                    list.add(stackToJson((ItemStack) ores.get(0), itemIdsInRecipes));
                }
            }
        }

        return list;
    }

    private static List<Map<String, Object>> shapelessOreToJson(ShapelessOreRecipe recipe,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<Map<String, Object>> list = new ArrayList<>();

        for (Object obj : recipe.getInput()) {
            if (obj instanceof ItemStack) {
                list.add(stackToJson((ItemStack) obj, itemIdsInRecipes));
            } else if (obj instanceof List<?>ores) {
                if (!ores.isEmpty() && ores.get(0) instanceof ItemStack) {
                    list.add(stackToJson((ItemStack) ores.get(0), itemIdsInRecipes));
                }
            }
        }

        return list;
    }
    // </editor-fold>

    private static void extractFurnaceRecipes(Map<String, List<Object>> jsonRecipes,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        List<Object> recipes = new ArrayList<>();

        FurnaceRecipes.smelting()
            .getSmeltingList()
            .forEach((input, output) -> {
                if (input == null || output == null) return;

                Map<String, Object> json = new LinkedHashMap<>();

                json.put("inputs", new Object[] { stackToJson(input, itemIdsInRecipes) });
                json.put("outputs", new Object[] { stackToJson(output, itemIdsInRecipes) });

                recipes.add(json);
            });

        jsonRecipes.put("furnace", recipes);
    }

    // <editor-fold desc="GT Recipes...">
    private static void extractGTRecipes(Map<String, List<Object>> recipes,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        RecipeMap.ALL_RECIPE_MAPS.forEach((machineName, recipeMap) -> {
            if (recipeMap == null || recipeMap.getAllRecipes()
                .isEmpty()) return;

            List<Object> json = new ArrayList<>();
            for (GTRecipe recipe : recipeMap.getAllRecipes()) {
                if (recipe == null) continue;

                json.add(convertGTRecipe(recipe, itemIdsInRecipes));
            }
            recipes.put(machineName, json);
        });
    }

    private static Map<String, Object> convertGTRecipe(GTRecipe recipe, Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        Map<String, Object> json = new LinkedHashMap<>();

        // Machine metadata
        json.put("duration", recipe.mDuration);
        json.put("euPerTick", recipe.mEUt);

        // Inputs
        List<Map<String, Object>> inputs = new ArrayList<>();
        if (recipe.mInputs != null) {
            for (ItemStack stack : recipe.mInputs) {
                if (stack != null) inputs.add(stackToJson(stack, itemIdsInRecipes));
            }
        }
        if (recipe.mFluidInputs != null) {
            for (FluidStack fs : recipe.mFluidInputs) {
                if (fs != null) inputs.add(fluidToJson(fs, itemIdsInRecipes));
            }
        }
        json.put("inputs", inputs);

        // Outputs
        List<Map<String, Object>> outputs = new ArrayList<>();
        if (recipe.mOutputs != null) {
            for (int i = 0; i < recipe.mOutputs.length; i++) {
                ItemStack stack = recipe.mOutputs[i];
                if (stack != null) {
                    Map<String, Object> out = stackToJson(stack, itemIdsInRecipes);
                    out.put("chance", recipe.getOutputChance(i) / 10000.0);
                    outputs.add(out);
                }
            }
        }
        if (recipe.mFluidOutputs != null) {
            for (FluidStack fs : recipe.mFluidOutputs) {
                if (fs != null) outputs.add(fluidToJson(fs, itemIdsInRecipes));
            }
        }
        json.put("outputs", outputs);

        // Extra metadata
        json.put("specialValue", recipe.mSpecialValue);

        return json;
    }

    private static Map<String, Object> fluidToJson(FluidStack fs, Set<Pair<Integer, Integer>> itemIdsInRecipes) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("type", "fluid");
        json.put(
            "id",
            fs.getFluid()
                .getName());
        json.put("amount", fs.amount);

        // itemIdsInRecipes.add(new Pair<>(fs.getFluidID(), 0));

        return json;
    }
    // </editor-fold>

    private static Map<String, String> itemToJson(Item item, int meta) {
        Map<String, String> map = new LinkedHashMap<>();

        map.put("displayName", new ItemStack(item, 1, meta).getDisplayName());

        return map;
    }

    private static void getAndExtractItems(Map<String, Object> jsonItems, File saveLocation,
        Set<Pair<Integer, Integer>> itemIdsInRecipes) throws IOException {
        TextureManager tm = Minecraft.getMinecraft()
            .getTextureManager();
        TextureMap itemMap = (TextureMap) tm.getTexture(TextureMap.locationItemsTexture);
        Map<String, String> json = new LinkedHashMap<>();

        // loop over all items
        for (Pair<Integer, Integer> pair : itemIdsInRecipes) {
            int id = pair.first();
            int meta = pair.second();

            Item item = Item.getItemById(id);
            if (item == null) {
                LOG.warn("item cannot be found by id: {}", id);
                continue;
            }

            IIcon icon = item.getIconFromDamage(meta);
            if (!(icon instanceof TextureAtlasSprite sprite)) {
                LOG.warn("Icon is not a TextureAtlasSprite: {}", new ItemStack(item, 1, meta).getDisplayName());
                continue;
            }

            // loop over frames
            for (int frameCount = 0; frameCount < sprite.getFrameCount(); frameCount++) {
                int[][] frames = sprite.getFrameTextureData(frameCount);
                if (frames == null || frames.length == 0) continue;

                int[] pixels = frames[0]; // first mipmap level
                int width = sprite.getIconWidth();
                int height = sprite.getIconHeight();

                if (width <= 0 || height <= 0) continue;

                // create image from pixel data
                BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                img.setRGB(0, 0, width, height, pixels, 0, width);

                String fileName = id + "_" + meta + "_" + frameCount + ".png";

                // write image
                File out = new File(saveLocation, fileName);
                if (!out.getParentFile()
                    .exists() && !out.mkdirs()) continue;
                ImageIO.write(img, "png", out);
            }

            jsonItems.put(id + "." + meta, itemToJson(item, meta));
        }
    }

    private static void writeToJson(File saveLocation, Object data) throws Exception {
        File file = new File(saveLocation, "recipes.json");
        if (!file.getParentFile()
            .exists() && !file.mkdirs()) {
            throw new Exception(
                "Cannot create directory at: " + file.getParentFile()
                    .getAbsolutePath());
        }

        try (FileWriter writer = new FileWriter(file)) {
            new GsonBuilder().setPrettyPrinting()
                .create()
                .toJson(data, writer);
        }
    }
}
