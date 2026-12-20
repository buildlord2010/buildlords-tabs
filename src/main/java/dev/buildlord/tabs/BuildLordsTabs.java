package dev.buildlord.tabs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * BuildLord's Tabs
 *
 * Yaratıcı mod envanterine 3 sekme ekler:
 *  1) Sancak harfleri (16 renk x harf/rakam/noktalama)
 *  2) Mini blok kafaları (oyundaki temel bloklar)
 *  3) Harf kafaları (meşe tahtası, taş, beton)
 *
 * Eşyalar, oyunun /give komutuyla kullandığı JSON biçiminden üretilir
 * (ItemStack.CODEC). Böylece Minecraft'ın iç sınıflarına az bağımlıyız.
 */
public final class BuildLordsTabs implements ModInitializer {
	public static final String MOD_ID = "buildlords_tabs";
	public static final Logger LOG = LoggerFactory.getLogger("BuildLordsTabs");

	/** Kafa profili için denenecek biçimler (ilk çalışan hatırlanır). */
	private static final int PROFILE_VARIANTS = 3;
	private static volatile int profileVariant = 0;

	@Override
	public void onInitialize() {
		JsonObject data = readData();

		List<Def> banners = Defs.banners(data);
		List<Def> blocks = Defs.blockHeads(data);
		List<Def> letters = Defs.letterHeads(data);

		registerTab("banners", "BuildLord's: Sancak Harfleri", () -> new ItemStack(Items.WHITE_BANNER), banners);
		registerTab("blocks", "BuildLord's: Mini Bloklar", () -> new ItemStack(Items.GRASS_BLOCK), blocks);
		registerTab("letters", "BuildLord's: Harf Kafaları", () -> new ItemStack(Items.NAME_TAG), letters);

		LOG.info("BuildLord's Tabs yüklendi: {} sancak, {} mini blok, {} harf kafası",
				banners.size(), blocks.size(), letters.size());
	}

	private static JsonObject readData() {
		try (InputStream in = BuildLordsTabs.class.getResourceAsStream("/assets/" + MOD_ID + "/data.json")) {
			if (in == null) {
				throw new IllegalStateException("data.json bulunamadı");
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new IllegalStateException("data.json okunamadı", e);
		}
	}

	private static void registerTab(String id, String title, Supplier<ItemStack> icon, List<Def> defs) {
		ResourceKey<CreativeModeTab> key = ResourceKey.create(
				Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(MOD_ID, id));

		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.literal(title))
				.icon(icon)
				.displayItems((params, output) -> fill(params, output, defs, id))
				.build();

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key, tab);
	}

	private static void fill(CreativeModeTab.ItemDisplayParameters params, CreativeModeTab.Output output,
							 List<Def> defs, String tabId) {
		RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, params.holders());
		Set<String> seen = new HashSet<>();
		int failed = 0;
		int duplicate = 0;
		String firstError = null;

		for (Def def : defs) {
			if (!seen.add(def.key())) {
				duplicate++;
				continue;
			}

			String[] err = new String[1];
			ItemStack stack = decode(ops, def.json(profileVariant), err);

			// Kafa profili biçimi bu sürümde farklıysa diğer biçimleri dene.
			if (stack == null && def.isHead()) {
				for (int v = 0; v < PROFILE_VARIANTS && stack == null; v++) {
					if (v == profileVariant) {
						continue;
					}
					String[] err2 = new String[1];
					stack = decode(ops, def.json(v), err2);
					if (stack != null) {
						profileVariant = v;
						LOG.info("Kafa profili biçimi {} ile çalıştı.", v);
					}
				}
			}

			if (stack == null) {
				failed++;
				if (firstError == null) {
					firstError = err[0];
				}
				continue;
			}

			try {
				output.accept(stack);
			} catch (RuntimeException e) {
				duplicate++;
			}
		}

		if (failed > 0) {
			LOG.warn("[{}] {} eşya oluşturulamadı. İlk hata: {}", tabId, failed, firstError);
		}
		if (duplicate > 0) {
			LOG.debug("[{}] {} tekrar eden eşya atlandı.", tabId, duplicate);
		}
	}

	private static ItemStack decode(RegistryOps<JsonElement> ops, JsonObject json, String[] errorOut) {
		return ItemStack.CODEC.parse(ops, json)
				.resultOrPartial(msg -> errorOut[0] = msg)
				.orElse(null);
	}

	// ------------------------------------------------------------------------------------

	/** Bir eşyanın JSON tarifi. */
	abstract static class Def {
		abstract JsonObject json(int profileVariant);

		abstract String key();

		boolean isHead() {
			return false;
		}
	}

	/** Eşya tariflerini veri dosyasından üretir. */
	static final class Defs {
		private Defs() {
		}

		// ---------- Sekme 1: Sancak harfleri ----------
		static List<Def> banners(JsonObject data) {
			List<Def> out = new ArrayList<>();
			JsonArray colors = data.getAsJsonArray("colors");
			JsonArray glyphs = data.getAsJsonArray("glyphs");

			for (JsonElement ce : colors) {
				JsonObject color = ce.getAsJsonObject();
				String bg = color.get("id").getAsString();
				String fg = color.get("fg").getAsString();
				String colorName = color.get("tr").getAsString();

				for (JsonElement ge : glyphs) {
					JsonObject glyph = ge.getAsJsonObject();
					String ch = glyph.get("c").getAsString();

					JsonArray patterns = new JsonArray();
					for (JsonElement le : glyph.getAsJsonArray("l")) {
						JsonArray layer = le.getAsJsonArray();
						JsonObject p = new JsonObject();
						p.addProperty("pattern", "minecraft:" + layer.get(0).getAsString());
						p.addProperty("color", layer.get(1).getAsString().equals("fg") ? fg : bg);
						patterns.add(p);
					}

					JsonObject components = new JsonObject();
					components.addProperty("minecraft:item_name", colorName + " Sancak: " + ch);
					components.add("minecraft:banner_patterns", patterns);

					JsonObject stack = new JsonObject();
					stack.addProperty("id", "minecraft:" + bg + "_banner");
					stack.addProperty("count", 1);
					stack.add("components", components);

					out.add(new FixedDef(stack, bg + ":" + ch));
				}
			}
			return out;
		}

		// ---------- Sekme 2: Mini blok kafaları ----------
		static List<Def> blockHeads(JsonObject data) {
			List<Def> out = new ArrayList<>();
			for (JsonElement e : data.getAsJsonArray("blocks")) {
				JsonObject b = e.getAsJsonObject();
				out.add(new HeadDef(b.get("n").getAsString(), b.get("h").getAsString()));
			}
			return out;
		}

		// ---------- Sekme 3: Harf kafaları ----------
		static List<Def> letterHeads(JsonObject data) {
			List<Def> out = new ArrayList<>();
			for (JsonElement se : data.getAsJsonArray("letters")) {
				JsonObject set = se.getAsJsonObject();
				String setName = set.get("tr").getAsString();
				for (JsonElement ie : set.getAsJsonArray("items")) {
					JsonObject item = ie.getAsJsonObject();
					out.add(new HeadDef(setName + ": " + item.get("n").getAsString(), item.get("h").getAsString()));
				}
			}
			return out;
		}
	}

	/** Hazır JSON'u olan eşya (sancaklar). */
	static final class FixedDef extends Def {
		private final JsonObject json;
		private final String key;

		FixedDef(JsonObject json, String key) {
			this.json = json;
			this.key = key;
		}

		@Override
		JsonObject json(int profileVariant) {
			return json;
		}

		@Override
		String key() {
			return key;
		}
	}

	/** Dokusu textures.minecraft.net üzerindeki bir oyuncu kafası. */
	static final class HeadDef extends Def {
		private static final String PROFILE_NAME = "BLTabs";
		private final String name;
		private final String hash;

		HeadDef(String name, String hash) {
			this.name = name;
			this.hash = hash;
		}

		@Override
		boolean isHead() {
			return true;
		}

		@Override
		String key() {
			return name + "#" + hash;
		}

		@Override
		JsonObject json(int variant) {
			String textureJson = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
			String value = java.util.Base64.getEncoder().encodeToString(textureJson.getBytes(StandardCharsets.UTF_8));

			JsonObject prop = new JsonObject();
			prop.addProperty("name", "textures");
			prop.addProperty("value", value);
			JsonArray props = new JsonArray();
			props.add(prop);

			JsonObject profile = new JsonObject();
			if (variant == 0 || variant == 2) {
				profile.addProperty("name", PROFILE_NAME);
			}
			if (variant == 2) {
				java.util.UUID uuid = java.util.UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.UTF_8));
				long msb = uuid.getMostSignificantBits();
				long lsb = uuid.getLeastSignificantBits();
				JsonArray id = new JsonArray();
				id.add((int) (msb >> 32));
				id.add((int) msb);
				id.add((int) (lsb >> 32));
				id.add((int) lsb);
				profile.add("id", id);
			}
			profile.add("properties", props);

			JsonObject components = new JsonObject();
			components.addProperty("minecraft:item_name", name);
			components.add("minecraft:profile", profile);

			JsonObject stack = new JsonObject();
			stack.addProperty("id", "minecraft:player_head");
			stack.addProperty("count", 1);
			stack.add("components", components);
			return stack;
		}
	}
}
