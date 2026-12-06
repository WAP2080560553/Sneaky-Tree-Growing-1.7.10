package net.qubikstudios.sneakytreegrowing.functions;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;
import net.qubikstudios.sneakytreegrowing.SneakyTreeGrowingMod;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.relauncher.Side;
import io.netty.util.AttributeKey;

/**
 * Tracks whether a connected client has this mod installed and formats chat messages accordingly:
 * <ul>
 * <li>if the client has the mod installed (or is local/singleplayer), sends a
 * {@link ChatComponentTranslation} so the client renders it in its own active language and
 * resource packs;</li>
 * <li>if the client does not have the mod installed, resolves the message server-side against
 * the player's reported Minecraft locale ({@code EntityPlayerMP#translator}) using this mod's
 * bundled {@code .lang} files (falling back to {@code en_US}), then sends plain
 * {@link ChatComponentText} so the client never sees a raw translation key.</li>
 * </ul>
 */
public final class ClientLocaleMessenger {

    private static final String CHANNEL_NAME = SneakyTreeGrowingMod.MODID;
    private static final String LANG_PATH_PREFIX = "/assets/sneakytreegrowing/lang/";
    private static final String DEFAULT_LOCALE = "en_US";

    private static final AttributeKey<Boolean> CLIENT_HAS_MOD = new AttributeKey<Boolean>(
        SneakyTreeGrowingMod.MODID + ":client_installed");

    private static final ConcurrentHashMap<String, Map<String, String>> LANG_CACHE = new ConcurrentHashMap<String, Map<String, String>>();

    private static boolean initialized;
    private static boolean translatorFieldLookedUp;
    private static Field translatorField;

    private ClientLocaleMessenger() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        // Registering a channel causes clients with this mod installed to announce CHANNEL_NAME
        // in their REGISTER handshake payload, without requiring clients without the mod to have it.
        NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL_NAME);
        FMLCommonHandler.instance()
            .bus()
            .register(new ClientLocaleMessenger());
    }

    @SubscribeEvent
    public void onChannelRegistration(FMLNetworkEvent.CustomPacketRegistrationEvent<?> event) {
        if (event.side != Side.SERVER || event.manager == null || event.manager.channel() == null) {
            return;
        }
        if ("REGISTER".equals(event.operation) && event.registrations.contains(CHANNEL_NAME)) {
            event.manager.channel()
                .attr(CLIENT_HAS_MOD)
                .set(Boolean.TRUE);
        } else if ("UNREGISTER".equals(event.operation) && event.registrations.contains(CHANNEL_NAME)) {
            event.manager.channel()
                .attr(CLIENT_HAS_MOD)
                .set(Boolean.FALSE);
        }
    }

    public static void sendMessage(EntityPlayerMP player, String translationKey) {
        if (player == null || player.playerNetServerHandler == null) {
            return;
        }
        IChatComponent component = hasClientMod(player) ? new ChatComponentTranslation(translationKey)
            : new ChatComponentText(translateForServerOnlyClient(player, translationKey));
        player.addChatMessage(component);
    }

    public static boolean hasClientMod(EntityPlayerMP player) {
        if (player == null || player.playerNetServerHandler == null
            || player.playerNetServerHandler.netManager == null) {
            return false;
        }
        NetworkManager manager = player.playerNetServerHandler.netManager;
        if (manager.isLocalChannel()) {
            return true;
        }
        if (manager.channel() == null) {
            return false;
        }
        return Boolean.TRUE.equals(
            manager.channel()
                .attr(CLIENT_HAS_MOD)
                .get());
    }

    private static String translateForServerOnlyClient(EntityPlayerMP player, String key) {
        String locale = normalizeLocale(getPlayerLocale(player));
        String translated = getLangMap(locale).get(key);
        if (translated != null) {
            return translated;
        }
        if (!DEFAULT_LOCALE.equals(locale)) {
            translated = getLangMap(DEFAULT_LOCALE).get(key);
            if (translated != null) {
                return translated;
            }
        }
        return StatCollector.translateToLocal(key);
    }

    private static String getPlayerLocale(EntityPlayerMP player) {
        Field field = getTranslatorField();
        if (field == null) {
            return DEFAULT_LOCALE;
        }
        try {
            Object value = field.get(player);
            if (value instanceof String && !((String) value).isEmpty()) {
                return (String) value;
            }
        } catch (IllegalAccessException ignored) {
            // Fall back to default locale.
        }
        return DEFAULT_LOCALE;
    }

    private static Field getTranslatorField() {
        if (!translatorFieldLookedUp) {
            translatorFieldLookedUp = true;
            Field found = findDeclaredField("translator");
            if (found == null) {
                found = findDeclaredField("field_71148_cg");
            }
            if (found != null) {
                found.setAccessible(true);
            }
            translatorField = found;
        }
        return translatorField;
    }

    private static Field findDeclaredField(String name) {
        try {
            return EntityPlayerMP.class.getDeclaredField(name);
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    private static String normalizeLocale(String raw) {
        if (raw == null || raw.isEmpty()) {
            return DEFAULT_LOCALE;
        }
        String trimmed = raw.trim();
        int sep = trimmed.indexOf('_');
        if (sep > 0 && sep < trimmed.length() - 1) {
            return trimmed.substring(0, sep)
                .toLowerCase(Locale.ROOT) + "_"
                + trimmed.substring(sep + 1)
                    .toUpperCase(Locale.ROOT);
        }
        return trimmed;
    }

    private static Map<String, String> getLangMap(String locale) {
        Map<String, String> cached = LANG_CACHE.get(locale);
        if (cached != null) {
            return cached;
        }
        Map<String, String> loaded = loadLangMap(locale);
        Map<String, String> existing = LANG_CACHE.putIfAbsent(locale, loaded);
        return existing != null ? existing : loaded;
    }

    private static Map<String, String> loadLangMap(String locale) {
        // Restrict locale token to safe characters before building a classpath path.
        if (!locale.matches("[A-Za-z0-9_]+")) {
            return Collections.emptyMap();
        }
        InputStream stream = ClientLocaleMessenger.class.getResourceAsStream(LANG_PATH_PREFIX + locale + ".lang");
        if (stream == null) {
            return Collections.emptyMap();
        }

        Map<String, String> map = new HashMap<String, String>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                map.put(line.substring(0, eq), line.substring(eq + 1));
            }
        } catch (IOException ignored) {
            // Return whatever entries were parsed cleanly.
        } finally {
            try {
                reader.close();
            } catch (IOException ignored) {
                // Ignore close errors.
            }
        }
        return Collections.unmodifiableMap(map);
    }
}
