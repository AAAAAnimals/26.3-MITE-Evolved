package com.mite.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
/** atv1129 and awy679-683: wall-clock click gate; atv1274/1434 imposed world-chat input. */
public final class MiteClientInputRules {
 private MiteClientInputRules(){} private static long disableClicksUntil;
 public static boolean clicksEnabled(){return disableClicksUntil < System.currentTimeMillis();}
 public static void removed(Screen screen){if(screen instanceof HorseInventoryScreen || screen instanceof MerchantScreen || screen instanceof MiteMerchantScreen)disableClicksUntil=System.currentTimeMillis()+1000L;}
 public static boolean worldChat(Screen screen){return Minecraft.getInstance().player!=null && screen instanceof ChatScreen && !(screen instanceof InBedChatScreen) && !(screen instanceof MiteImposedChatScreen);}
 public static Screen mouseScreen(Screen screen){return worldChat(screen)?null:screen;}
}
