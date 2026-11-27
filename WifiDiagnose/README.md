# WLAN-Diagnose (Kotlin, Jetpack Compose)

Zeigt WLAN-Infos, erkennt „verbunden, aber kein Internet“ und erklärt die MAC-Adress-Optionen von Android.
Die App **liest nur** – sie ändert nichts am System und braucht kein Root.

## Was Android normalen Apps erlaubt

| Funktion | Möglich? | Hinweis |
|---|---|---|
| SSID anzeigen | Ja, mit Standort-Berechtigung | Ohne `ACCESS_FINE_LOCATION` liefert Android „<unknown ssid>“ |
| Signalstärke, Frequenz, Link-Speed, IP, Gateway, DNS | Ja | `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` (normale Berechtigungen) |
| Internet-Erkennung / Captive Portal | Ja | `NetworkCapabilities` + eigener HTTP-204-Test |
| Echte WLAN-MAC lesen | **Nein** (seit Android 10/11) | `WifiInfo` liefert `02:00:00:00:00:00`, `NetworkInterface` liefert `null` |
| MAC-Typ (zufällig/Geräte) erkennen | Nur mit sichtbarer Adresse | Heuristik über das „locally administered“-Bit; die App bietet ein Eingabefeld, um eine aus den Einstellungen kopierte MAC zu prüfen |
| Signalverlauf (Live-Diagramm) | Ja | Sekündliche Messung der Signalstärke, ohne Standort-Berechtigung |
| WLAN-Scanner (Netze in der Umgebung) | Ja, mit Einschränkung | Braucht Standort-Berechtigung und eingeschaltete Standortdienste; Android begrenzt Suchläufe (ca. 4 pro 2 Minuten) |
| MAC ändern / festlegen | **Nein** | Nur Root/System. Der Nutzer kann pro WLAN in den Systemeinstellungen zwischen zufälliger und Geräte-MAC wählen. Die App öffnet dafür nur die Einstellungen |

## Projektstruktur

```
WifiDiagnose/
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradle/libs.versions.toml        Versionskatalog
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (strings, themes, network_security_config)
        └── java/de/example/wifidiagnose/
            ├── MainActivity.kt          Einstieg, Berechtigungs-Launcher
            ├── data/
            │   ├── WifiModels.kt        Datenklassen, Signalqualität
            │   ├── WifiMonitor.kt       NetworkCallback + HTTP-Test
            │   └── MacInspector.kt      MAC-Lesen und -Klassifizierung
            └── ui/
                ├── WifiViewModel.kt     Zustand, Diagnose-Logik
                ├── Dashboard.kt         Screens/Karten
                ├── Components.kt        Wiederverwendbare Bausteine
                └── theme/Theme.kt       Dark/Light, Statusfarben
```

## Installation in Android Studio

1. ZIP entpacken, Android Studio (aktuelle Version, JDK 17+ ist enthalten) öffnen: **File → Open** → Ordner `WifiDiagnose`.
2. Warten, bis der Gradle-Sync fertig ist. Fehlt SDK 36, bietet Android Studio den Download an (oder **Settings → Languages & Frameworks → Android SDK**).
3. **Auf einem echten Handy testen (empfohlen, da ein Emulator kein echtes WLAN hat):**
   - Entwickleroptionen aktivieren (Einstellungen → Über das Telefon → 7× auf „Build-Nummer“ tippen).
   - „USB-Debugging“ oder „Drahtloses Debuggen“ einschalten, Gerät verbinden und bestätigen.
   - Gerät oben in der Geräteauswahl wählen, **Run ▶**.
4. Beim ersten Start „Erlauben“ tippen, damit die SSID sichtbar wird.
5. Alternativ APK bauen: **Build → Build Bundle(s)/APK(s) → Build APK(s)**.

## Testfälle

- **Normal:** WLAN mit Internet → grüner Status „Internet verfügbar“.
- **Kein Internet:** Am Router die WAN-Verbindung trennen → roter Status „WLAN verbunden, aber kein Internet“.
- **Captive Portal:** Gäste-WLAN mit Anmeldeseite → Status „Anmeldung nötig“.
- **MAC-Typ:** In den WLAN-Details auf „Geräte-MAC“ bzw. „Zufällige MAC“ umstellen, Adresse in das Eingabefeld kopieren und prüfen.
- **Berechtigung entziehen:** Standort verweigern → SSID zeigt „Berechtigung fehlt“, alles andere funktioniert weiter.

## Hinweise

- Die Versionen (AGP 8.13, Kotlin 2.2.20, Compose BOM 2025.09.00) sind bewusst konservativ gewählt; Android Studio darf ein Update vorschlagen.
- Klartext-HTTP ist nur für `connectivitycheck.gstatic.com` freigeschaltet (Captive-Portal-Erkennung).
- minSdk 29 (Android 10), targetSdk 36.

## Als normale App aufs Handy installieren

Die App hat jetzt ein eigenes Launcher-Icon (WLAN-Symbol, unterstützt Themed Icons) und erscheint nach der Installation im App-Drawer wie jede andere App.

**Variante A – Android Studio:** Handy per USB verbinden, **Run ▶**. Die App bleibt danach installiert. Oder **Build → Build APK(s)** und die Datei `app/build/outputs/apk/debug/app-debug.apk` aufs Handy kopieren.

**Variante B – ohne Android Studio (GitHub):** Projekt in ein neues GitHub-Repository hochladen. Unter **Actions → APK bauen → Run workflow** wird die APK gebaut; danach als Artefakt „WLAN-Diagnose-APK“ herunterladen.

**APK auf dem Handy installieren:** Datei öffnen und „Aus dieser Quelle installieren“ erlauben (Einstellungen → Apps → Spezieller App-Zugriff → Unbekannte Apps installieren). Play Protect kann bei Debug-APKs warnen; das ist normal.

## Fehlersuche beim GitHub-Build

- Der Workflow `.github/workflows/build-apk.yml` findet den Projektordner selbst und braucht weder `gradlew` noch den Gradle-Wrapper.
- Schlägt der Build fehl: Actions → roter Lauf → `build` → roten Schritt öffnen → letzte Zeilen kopieren.
