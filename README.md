# Larine TV Launcher — Android TV / Google TV

Launcher léger, rapide et **sans publicité ni traqueur**, inspiré d'Apple TV (épuré) et de Projectivy (personnalisation).
Kotlin · Jetpack Compose for TV (`androidx.tv:tv-material`) · minSdk 29 (Android 10+) · targetSdk 35.

## Fonctionnalités

| Domaine | Détail |
|---|---|
| Accueil Apple TV | Bannières 16:9, zoom + halo au focus, nom sous la carte focalisée, navigation D-Pad 100 % |
| Fonds 4K dynamiques | Pexels (nature / villes, clé gratuite) ou Picsum sans clé · images 3840 px décodées à la taille de l'écran · cache disque 300 Mo · rotation hors-ligne · fondu enchaîné sans flash · effet Ken Burns optionnel |
| Barre supérieure | Horloge (12/24 h), date localisée, météo Open-Meteo (26 villes tunisiennes), prochaine prière 🕌 |
| Prières | API Aladhan **méthode 18 = Tunisie** (Ministère des Affaires Religieuses) + calcul astronomique local hors-ligne (18°/18°) |
| Géolocalisation | Par IP (les box n'ont pas de GPS) → ville tunisienne la plus proche ; sélection manuelle possible |
| Réorganisation | Appui long OK (ou touche Menu) → « Déplacer » → ◀ ▶ → OK |
| IPTV | Détection auto (TiviMate, Smarters, XCIPTV, OTT Navigator, Perfect Player, IBO, Sparkle…) + marquage manuel |
| Toutes les apps | Grille complète, menu contextuel (favori, IPTV, infos, désinstaller) |
| Test DNS | Vraies requêtes DNS UDP (médiane, min, perte) : Cloudflare, Google, Quad9, AdGuard, OpenDNS, CleanBrowsing, Control D, Mullvad + DNS de votre box. Application en 1 clic du DNS privé (DoT) |
| Test de vitesse | Ping, gigue, débit descendant (4 flux) et montant (3 flux) via Cloudflare (PoP le plus proche), jauge logarithmique, verdict streaming |
| Système | Paramètres TV, launcher par défaut (RoleManager / écrans système), remplacement du bouton Home par accessibilité (Google TV) |
| Langues | Français, العربية (RTL complet, chiffres latins ar-TN), English — choix dans l'app |

## Compiler l'APK

### Option A — Android Studio (recommandé)
1. Ouvrir le dossier `ZenTVLauncher` (Android Studio Ladybug 2024.2 ou plus récent, JDK 17).
2. *(Optionnel)* ajouter dans `local.properties` : `PEXELS_API_KEY=votre_cle` (gratuite sur https://www.pexels.com/api/).
3. `Build ▸ Build APK(s)` ou en ligne de commande :
   ```bash
   ./gradlew assembleRelease
   ```
4. APK : `app/build/outputs/apk/release/app-release.apk`
   (signé avec la clé debug si aucun `keystore.properties` n'existe → installable directement).

### Option B — GitHub Actions (sans rien installer)
Poussez le projet sur un dépôt GitHub : le workflow `.github/workflows/build-apk.yml` compile l'APK automatiquement
(onglet **Actions ▸ dernier build ▸ Artifacts**). Ajoutez le secret `PEXELS_API_KEY` si vous voulez la clé intégrée.

### Signature release personnelle (facultatif)
Créer `keystore.properties` à la racine :
```
storeFile=zentv.jks
storePassword=...
keyAlias=zentv
keyPassword=...
```

## Installation sur la TV
```bash
adb connect <IP_TV>:5555
adb install -r app-release.apk
```
Ou via clé USB / « Send Files to TV » / Downloader.

### Définir comme launcher par défaut
- **Android TV classique / box Android** : bouton Accueil → choisir *Larine TV Launcher* → *Toujours*,
  ou *Paramètres du launcher ▸ Définir comme launcher par défaut*.
- **Google TV / Chromecast / TV récentes** : le système bloque le changement. Activez
  *Paramètres ▸ Accessibilité ▸ Larine TV – Bouton Accueil* (même méthode que Projectivy).
- **Avancé (réversible)** : `adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx`
  (réactiver : `adb shell pm enable com.google.android.apps.tv.launcherx`).

### DNS privé en un clic (facultatif)
```bash
adb shell pm grant com.zentv.launcher android.permission.WRITE_SECURE_SETTINGS
```
Ensuite, dans *Test DNS*, sélectionnez le serveur le plus rapide → *Appliquer* (DNS-over-TLS, Android 9+).

## Architecture

```
app/src/main/java/com/zentv/launcher/
├── LauncherApp.kt              Application + AppContainer (DI manuelle, OkHttp, Coil)
├── MainActivity.kt             Activité HOME (singleTask), langue, RTL, tâches au 1er plan
├── data/
│   ├── apps/                   AppRepository (Leanback + Launcher, MAJ auto), IptvDetector, AppIconCache (LRU)
│   ├── prefs/                  SettingsRepository (DataStore)
│   ├── location/               TunisianCities (26 villes FR/AR/EN), LocationRepository (IP)
│   ├── weather/                WeatherRepository (Open-Meteo + cache)
│   ├── prayer/                 PrayerRepository (Aladhan méthode 18 + cache), PrayerCalculator (hors-ligne)
│   └── wallpaper/              WallpaperRepository (Pexels / Picsum, historique hors-ligne)
├── net/                        DnsTester (UDP brut), SpeedTester (Cloudflare multi-flux), PrivateDnsManager, Http
├── system/SystemActions.kt     Paramètres TV, launcher par défaut, accessibilité, infos/désinstallation
├── service/HomeOverrideService Accessibilité : remplace le launcher d'origine au bouton Home
├── util/LocaleHelper.kt        FR / AR (RTL) / EN indépendants de la langue système
└── ui/
    ├── LauncherRoot.kt         Navigation légère (sans lib) + fond partagé
    ├── LauncherViewModel.kt    État accueil, favoris, météo, prières, rotation fonds
    ├── ToolsViewModel.kt       Tests DNS / vitesse
    ├── components/             AppCard, TopBar, WallpaperBackground, dialogues, boutons « verre »
    ├── home/ apps/ tools/ settings/
    └── theme/
```

Choix de performance : aucune lib de DI ni de navigation, aucune analytics/pub, réseau suspendu quand le
launcher n'est pas visible, horloge rafraîchie à la minute, bitmaps décodés à la résolution de l'écran,
R8 + shrinkResources en release.

## Services tiers utilisés (gratuits)
Open-Meteo (météo) · Aladhan (prières) · ipwho.is (géolocalisation IP) · Pexels / Picsum (photos) · Cloudflare speed (test de débit).
