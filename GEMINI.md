# LingoStacks — Workspace Guidelines

Mobilní jazyková aplikace **LingoStacks** (Android Kotlin / Jetpack Compose v `app/`, iOS SwiftUI v `ios/`, Firebase / Cloud Firestore).

## Veřejný repozitář & ochrana citlivých dat
- Repozitář: `origin` → `https://github.com/radekvlk/LingoStacks.git` (větev `main`, **VEŘEJNÝ repozitář**).
- **Nikdy necommituj** klíče, keystory, service accounty ani build artefakty (`*.keystore`, `*.jks`, `play-publisher-key*.json`, `*-service-account*.json`, `.env`, `local.properties`, `*.apk`, `*.aab`). Před každým commitem vždy ověř `git diff --cached --name-only`.
- Po každé dokončené úpravě automaticky proveď `git add`, `git commit` a `git push origin main`.

## Sestavení APK a vydávání GitHub Releases
1. Před spuštěním kompilace nového APK (`gradlew assembleRelease` / `assembleDebug`) se vždy nejprve zeptej uživatele, zda nechce do sestavení ještě něco přidat. Výjimkou jsou pokyny **`TEST`** nebo **`EMU`** (případně explicitní pokyn ke spuštění v emulátoru), které znamenají rovnou sestavit APK a spustit ho v emulátoru `emulator-5554` bez publikace GitHub Release.
2. Produkční APK sestavuj až po schválení uživatelem (pokyn **`git`**) standardně v režimu `assembleRelease` (bez `debuggable`, podepsané release keystorem).
3. Po schváleném vydání pushni zdrojový kód na GitHub a publikuj nový **GitHub Release** s přiloženým `.apk` pro OTA aktualizaci.
4. Poznámky k vydání (changelog) v GitHub Release piš vždy dvojjazyčně se značkami `[CS]` a `[EN]` (`[CS]\n...\n\n[EN]\n...`).
5. Pokud v systému právě běží Android emulátor (`adb devices` hlásí `emulator-5554`), nové APK po sestavení rovnou nainstaluj a spusť i v něm.
6. Číslování verze (`versionName` v `app/build.gradle.kts`) vždy navazuj postupně (`+0.0.1`) přímo na poslední vydanou verzi na GitHubu bez přeskakování.

## Jazyk
- S uživatelem komunikuj vždy **česky**.
