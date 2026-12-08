package com.flexurloot.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/**
 * Zero-dependency soft-compatibility bridge for EMI and JEI.
 * Lets players ALT + Left Click any ingredient in EMI/JEI sidebars or recipe viewers
 * to insert its '#item' reference token straight into chat, and prevents Flex ur Loot's
 * bottom selection tray from overlapping EMI/JEI search bars.
 */
public final class RecipeViewerCompat {
    private static final int SEARCH_BAR_GAP = 4;
    private static final int JEI_BOTTOM_BAR_RESERVE = 26;

    private static boolean emiInitialized = false;
    private static Method emiGetHovered3 = null;
    private static Method emiGetHovered2 = null;
    private static Method emiGetHovered0 = null;
    private static Method emiIsDisabled = null;
    private static Field emiSearchField = null;
    private static Method emiInteractionGetStack = null;
    private static Method emiIngredientGetEmiStacks = null;
    private static Method emiStackGetItemStack = null;

    private static boolean jeiInitialized = false;
    private static Method jeiGetRuntime = null;
    private static Class<?> jeiIngredientTypeClass = null;
    private static Object jeiItemStackType = null;
    private static Method jeiRuntimeGetIngredientList = null;
    private static Method jeiRuntimeGetBookmark = null;
    private static Method jeiRuntimeGetRecipesGui = null;
    private static Method jeiListIsDisplayed = null;
    private static Method jeiListUnderMouse = null;
    private static Method jeiBookmarkUnderMouse = null;
    private static Method jeiRecipesUnderMouseTyped = null;
    private static Method jeiTypedGetItemStack = null;
    private static Method jeiTypedGetIngredient = null;

    private RecipeViewerCompat() {
    }

    public static ItemStack getHoveredRecipeItem(double mouseX, double mouseY) {
        ItemStack emiStack = tryGetEmiHovered((int) mouseX, (int) mouseY);
        if (!emiStack.isEmpty()) {
            return emiStack;
        }
        return tryGetJeiHovered();
    }

    /**
     * Lifts a bottom-anchored tray above EMI's or JEI's bottom search bar if they would overlap.
     */
    public static int avoidBottomSearchBar(int screenWidth, int screenHeight, int baseY, int trayHeight) {
        // 1. Exact bounds check against EMI's live search widget
        if (ModList.get().isLoaded("emi")) {
            initEmi();
            try {
                boolean disabled = emiIsDisabled != null && Boolean.TRUE.equals(emiIsDisabled.invoke(null));
                if (!disabled && emiSearchField != null) {
                    Object searchObj = emiSearchField.get(null);
                    if (searchObj instanceof EditBox searchBox && searchBox.visible && searchBox.getWidth() > 0) {
                        int sx = searchBox.getX();
                        int sy = searchBox.getY();
                        int sw = searchBox.getWidth();
                        int sh = searchBox.getHeight();
                        boolean nearCenter = sx < (screenWidth * 3) / 4 && (sx + sw) > screenWidth / 4;
                        boolean overlapsY = baseY + trayHeight > sy - 2 && baseY < sy + sh + 2;
                        if (nearCenter && overlapsY) {
                            return Math.max(4, sy - trayHeight - SEARCH_BAR_GAP);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Fallback clearance when JEI's ingredient overlay is displayed at the bottom
        if (ModList.get().isLoaded("jei") && isJeiOverlayDisplayed()) {
            int maxSafeY = Math.max(4, screenHeight - trayHeight - JEI_BOTTOM_BAR_RESERVE);
            return Math.min(baseY, maxSafeY);
        }

        return baseY;
    }

    public static String toReferenceToken(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem() == Items.AIR) {
            return "";
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return "";
        }
        return "minecraft".equals(id.getNamespace()) ? "#" + id.getPath() : "#" + id;
    }

    private static void initEmi() {
        if (emiInitialized) {
            return;
        }
        emiInitialized = true;
        try {
            Class<?> mgr = Class.forName("dev.emi.emi.screen.EmiScreenManager");
            emiGetHovered3 = findMethod(mgr, "getHoveredStack", int.class, int.class, boolean.class);
            emiGetHovered2 = findMethod(mgr, "getHoveredStack", int.class, int.class);
            emiGetHovered0 = findMethod(mgr, "getHoveredStack");
            emiIsDisabled = findMethod(mgr, "isDisabled");
            try {
                emiSearchField = mgr.getField("search");
            } catch (NoSuchFieldException ignored) {
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> interactionClass = Class.forName("dev.emi.emi.api.stack.EmiStackInteraction");
            emiInteractionGetStack = findMethod(interactionClass, "getStack");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> ingredientClass = Class.forName("dev.emi.emi.api.stack.EmiIngredient");
            emiIngredientGetEmiStacks = findMethod(ingredientClass, "getEmiStacks");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> emiStackClass = Class.forName("dev.emi.emi.api.stack.EmiStack");
            emiStackGetItemStack = findMethod(emiStackClass, "getItemStack");
        } catch (Throwable ignored) {
        }
    }

    private static ItemStack tryGetEmiHovered(int mouseX, int mouseY) {
        if (!ModList.get().isLoaded("emi")) {
            return ItemStack.EMPTY;
        }
        initEmi();

        try {
            if (emiIsDisabled != null && Boolean.TRUE.equals(emiIsDisabled.invoke(null))) {
                return ItemStack.EMPTY;
            }
            Object raw = null;
            if (emiGetHovered3 != null) {
                raw = emiGetHovered3.invoke(null, mouseX, mouseY, false);
                ItemStack first = extractEmiItemStack(raw);
                if (!first.isEmpty()) {
                    return first;
                }
                raw = emiGetHovered3.invoke(null, mouseX, mouseY, true);
            } else if (emiGetHovered2 != null) {
                raw = emiGetHovered2.invoke(null, mouseX, mouseY);
            } else if (emiGetHovered0 != null) {
                raw = emiGetHovered0.invoke(null);
            }
            return extractEmiItemStack(raw);
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static ItemStack extractEmiItemStack(Object obj) throws Exception {
        if (obj == null) {
            return ItemStack.EMPTY;
        }
        // EmiStackInteraction -> getStack() -> EmiIngredient
        if (emiInteractionGetStack != null && emiInteractionGetStack.getDeclaringClass().isInstance(obj)) {
            obj = emiInteractionGetStack.invoke(obj);
            if (obj == null) {
                return ItemStack.EMPTY;
            }
        }
        // EmiStack -> getItemStack()
        if (emiStackGetItemStack != null && emiStackGetItemStack.getDeclaringClass().isInstance(obj)) {
            Object stackObj = emiStackGetItemStack.invoke(obj);
            if (stackObj instanceof ItemStack stack && !stack.isEmpty()) {
                return stack;
            }
        }
        // EmiIngredient -> getEmiStacks() -> List<EmiStack>
        if (emiIngredientGetEmiStacks != null && emiIngredientGetEmiStacks.getDeclaringClass().isInstance(obj)) {
            Object listObj = emiIngredientGetEmiStacks.invoke(obj);
            if (listObj instanceof List<?> list && !list.isEmpty()) {
                Object first = list.getFirst();
                if (first != null && emiStackGetItemStack != null && emiStackGetItemStack.getDeclaringClass().isInstance(first)) {
                    Object stackObj = emiStackGetItemStack.invoke(first);
                    if (stackObj instanceof ItemStack stack && !stack.isEmpty()) {
                        return stack;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static void initJei() {
        if (jeiInitialized) {
            return;
        }
        jeiInitialized = true;
        try {
            Class<?> internal = Class.forName("mezz.jei.common.Internal");
            jeiGetRuntime = findMethod(internal, "getJeiRuntime");
        } catch (Throwable ignored) {
        }
        try {
            jeiIngredientTypeClass = Class.forName("mezz.jei.api.ingredients.IIngredientType");
            Class<?> vanillaTypes = Class.forName("mezz.jei.api.constants.VanillaTypes");
            jeiItemStackType = vanillaTypes.getField("ITEM_STACK").get(null);
        } catch (Throwable ignored) {
        }
        try {
            Class<?> runtimeClass = Class.forName("mezz.jei.api.runtime.IJeiRuntime");
            jeiRuntimeGetIngredientList = findMethod(runtimeClass, "getIngredientListOverlay");
            jeiRuntimeGetBookmark = findMethod(runtimeClass, "getBookmarkOverlay");
            jeiRuntimeGetRecipesGui = findMethod(runtimeClass, "getRecipesGui");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> listOverlayClass = Class.forName("mezz.jei.api.runtime.IIngredientListOverlay");
            jeiListIsDisplayed = findMethod(listOverlayClass, "isListDisplayed");
            jeiListUnderMouse = findMethod(listOverlayClass, "getIngredientUnderMouse");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> bookmarkClass = Class.forName("mezz.jei.api.runtime.IBookmarkOverlay");
            jeiBookmarkUnderMouse = findMethod(bookmarkClass, "getIngredientUnderMouse");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> recipesGuiClass = Class.forName("mezz.jei.api.runtime.IRecipesGui");
            if (jeiIngredientTypeClass != null) {
                jeiRecipesUnderMouseTyped = findMethod(recipesGuiClass, "getIngredientUnderMouse", jeiIngredientTypeClass);
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> typedClass = Class.forName("mezz.jei.api.ingredients.ITypedIngredient");
            jeiTypedGetItemStack = findMethod(typedClass, "getItemStack");
            jeiTypedGetIngredient = findMethod(typedClass, "getIngredient");
        } catch (Throwable ignored) {
        }
    }

    private static boolean isJeiOverlayDisplayed() {
        initJei();
        if (jeiGetRuntime == null || jeiRuntimeGetIngredientList == null || jeiListIsDisplayed == null) {
            return false;
        }
        try {
            Object runtime = jeiGetRuntime.invoke(null);
            if (runtime == null) {
                return false;
            }
            Object listOverlay = jeiRuntimeGetIngredientList.invoke(runtime);
            return listOverlay != null && Boolean.TRUE.equals(jeiListIsDisplayed.invoke(listOverlay));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static ItemStack tryGetJeiHovered() {
        if (!ModList.get().isLoaded("jei")) {
            return ItemStack.EMPTY;
        }
        initJei();
        if (jeiGetRuntime == null) {
            return ItemStack.EMPTY;
        }

        try {
            Object runtime = jeiGetRuntime.invoke(null);
            if (runtime == null) {
                return ItemStack.EMPTY;
            }

            if (jeiRuntimeGetIngredientList != null && jeiListUnderMouse != null) {
                Object overlay = jeiRuntimeGetIngredientList.invoke(runtime);
                if (overlay != null) {
                    ItemStack found = unwrapJeiIngredient(jeiListUnderMouse.invoke(overlay));
                    if (!found.isEmpty()) {
                        return found;
                    }
                }
            }
            if (jeiRuntimeGetBookmark != null && jeiBookmarkUnderMouse != null) {
                Object overlay = jeiRuntimeGetBookmark.invoke(runtime);
                if (overlay != null) {
                    ItemStack found = unwrapJeiIngredient(jeiBookmarkUnderMouse.invoke(overlay));
                    if (!found.isEmpty()) {
                        return found;
                    }
                }
            }
            if (jeiRuntimeGetRecipesGui != null && jeiRecipesUnderMouseTyped != null && jeiItemStackType != null) {
                Object recipesGui = jeiRuntimeGetRecipesGui.invoke(runtime);
                if (recipesGui != null) {
                    ItemStack found = unwrapJeiIngredient(jeiRecipesUnderMouseTyped.invoke(recipesGui, jeiItemStackType));
                    if (!found.isEmpty()) {
                        return found;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack unwrapJeiIngredient(Object result) throws Exception {
        if (result instanceof Optional<?> opt) {
            result = opt.orElse(null);
        }
        if (result == null) {
            return ItemStack.EMPTY;
        }
        if (result instanceof ItemStack stack && !stack.isEmpty()) {
            return stack;
        }
        if (jeiTypedGetItemStack != null && jeiTypedGetItemStack.getDeclaringClass().isInstance(result)) {
            Object optStack = jeiTypedGetItemStack.invoke(result);
            if (optStack instanceof Optional<?> opt && opt.isPresent() && opt.get() instanceof ItemStack stack && !stack.isEmpty()) {
                return stack;
            }
        }
        if (jeiTypedGetIngredient != null && jeiTypedGetIngredient.getDeclaringClass().isInstance(result)) {
            Object ing = jeiTypedGetIngredient.invoke(result);
            if (ing instanceof ItemStack stack && !stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static Method findMethod(Class<?> clazz, String name, Class<?>... params) {
        try {
            return clazz.getMethod(name, params);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
