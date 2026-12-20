# BuildLord's Tabs (Fabric, Minecraft 26.3, sadece istemci)

Yaratıcı mod envanterine 3 sekme ekler:

1. **Sancak Harfleri** – 16 sancak rengi x (A-Z, 0-9, noktalama). Sancak koyuysa harf beyaz, açıksa siyah.
2. **Mini Bloklar** – oyundaki temel blokların mini kafa hali (ahşap, taş, maden, metal, değerli taş, yün, diğer).
3. **Harf Kafaları** – Meşe tahtası, taş ve beton (16 renk) harf/rakam/noktalama kafaları.

Gereksinimler: Minecraft 26.3, Fabric Loader 0.20.1+, Fabric API (26.3), Java 25.

## Derleme (GitHub Actions ile, bilgisayara bir şey kurmadan)

1. github.com'da ücretsiz hesap aç, **New repository** de (adı: `buildlords-tabs`, Public).
2. Bu klasörün İÇİNDEKİ her şeyi (`.github` klasörü dahil) depoya yükle.
3. Depoda **Actions** sekmesi > son çalışma > aşağıda **Artifacts** > `BuildLords-Tabs-jar` indir.
4. Zip'in içindeki `buildlords-tabs-1.0.0.jar` dosyasını `mods` klasörüne at (Fabric API ile birlikte).

## Veri kaynakları

- Sancak tarifleri: 256Arts/Minecraft-Letter-Banners (CC0).
- Kafa dokuları: Minecraft-Heads.com herkese açık verisi (Random-MC/MinecraftHeads yansısı).
- `tools/generate_data.py`, `data.json` dosyasını üretmek için kullanıldı.

## Not

Kafalar `textures.minecraft.net` dokularını kullanır; modu olmayan oyuncular da (sunucuda) kafaları görür.
Yaratıcı moddaki eşyaları sunucu kabul etmelidir (vanilla sunucular kabul eder).
