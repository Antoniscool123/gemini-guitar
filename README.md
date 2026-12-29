# AI Guitar Coach (Offline-first Android App)

En offline-first guitar-coach app til Android med real-time DSP (YIN pitch detection, timing-måling, tuner og lav-latens metronom), 8 indbyggede øvelser, auto-BPM speed trainer og valgfri **100 % lokal AI-coach** via `llama.cpp` (`.gguf`-modeller).

Ingen cloud-API'er, ingen API-nøgler og ingen rå lyd forlader telefonen.

## 1. Push projektet til GitHub og byg APK'en

1. Opret et tomt repository på GitHub (f.eks. `ai-guitar-coach`).
2. Pak denne mappe ud og push filerne til `main`-branchen:
   ```bash
   git init
   git branch -M main
   git add .
   git commit -m "Initial AI Guitar Coach project"
   git remote add origin https://github.com/<dit-brugernavn>/ai-guitar-coach.git
   git push -u origin main
   ```
3. GitHub Actions starter automatisk (du kan også køre den manuelt under **Actions → Build AI Guitar Coach APK → Run workflow**).

> Første kørsel tager typisk ca. 8–12 minutter pga. `llama.cpp` NDK-kompilering til `arm64-v8a`. Efterfølgende kørsler bruger cache og går langt hurtigere.

## 2. Download den færdige APK

1. Åbn fanen **Actions** i dit GitHub-repository.
2. Klik på den seneste grønne kørsel af **Build AI Guitar Coach APK**.
3. Rul ned til **Artifacts**, og download **`ai-guitar-coach-arm64-v8a-debug`**.
4. Pak ZIP-filen ud for at få `ai-guitar-coach-arm64-v8a-debug.apk`.

## 3. Installér APK'en på din Android-telefon

1. Overfør `.apk`-filen til din Android-telefon (`arm64-v8a` / moderne Android 8.0+).
2. Åbn filen fra Filhåndtering.
3. Tillad **Installer ukendte apps**, når Android beder om det.
4. Åbn **AI Guitar Coach** — appen virker straks med **Basis-mode coach**, tuner, metronom og alle 8 øvelser.

## 4. Tilføj din lokale `.gguf` AI-model

Der er bevidst **ingen** stor modelfil bundlet i APK'en, så APK'en forbliver lille og hurtig at installere:

- **Let profil (4–6 GB RAM):** 1B–1.5B instruct-model i `Q4_K_M` (~0,7–1,1 GB)
- **Balanceret profil (8+ GB RAM):** 3B instruct-model i `Q4_K_M` (~1,8–2,2 GB)

Sådan indlæser du modellen:
1. Tryk på tandhjulsikonet (**Indstillinger**) øverst til højre.
2. Under **LOKAL AI-MODEL** vælger du enten:
   - **Importér .gguf-fil** (hvis du allerede har downloadet filen til telefonen), eller
   - **Hent via direkte .gguf-URL** (indsæt et direkte download-link, f.eks. fra Hugging Face).
3. Tryk **Indlæs** — derefter skifter statuspillen i toppen til grøn **`Klar offline`**.

## 5. Valgfri release-signing i GitHub Actions

Debug-APK'en virker direkte uden secrets. Hvis du ønsker en signeret release-APK, skal du tilføje disse 4 secrets under **Settings → Secrets and variables → Actions**:

- `KEYSTORE_BASE64` (base64-kodet `.jks`-fil)
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Push derefter et tag (f.eks. `git tag v1.0.0 && git push --tags`) for automatisk at oprette en GitHub Release med APK'erne vedhæftet.

## 6. Lokal udvikling (valgfrit)

Projektet bruger `app/src/main/cpp/third_party/llama.cpp` (ikke et git submodule). For at bygge lokalt i Android Studio skal du først køre:
```bash
git clone --depth 1 https://github.com/ggml-org/llama.cpp.git app/src/main/cpp/third_party/llama.cpp
```
