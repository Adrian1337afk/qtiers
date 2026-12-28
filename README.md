<img src="common/src/main/resources/assets/qtiers/icon.png" width="96" align="right" alt="QTiers logo">

# QTiers

**Every PvP tier list, right next to a player's name.**

QTiers is a Fabric client mod that shows players' tier-list ranks in nametags and in the tab list. It covers six tier lists at once:

| Tier list | Label |
|---|---|
| [MCTiers](https://mctiers.net) | MCT |
| [PvPTiers](https://pvptiers.com) | PVP |
| [SubTiers](https://subtiers.net) | SUB |
| [MCPVP](https://www.mcpvp.com) | MC |
| [PVPHQ](https://pvphq.com) | HQ |
| [Minemen Club](https://minemen.club/leaderboards/modern) (modern) | MMT |

It works like TierTagger, but covers every site, and each site keeps its own icons. It runs only on your client, so it works on any server, including ones with custom nametags like mcpvp.club.

**Minecraft versions:** every version from 1.21 to 26.4.1.

![Profile screen for qdran](profile-screen.png)

## Features

### Tiers next to names
- Put each tier list on the **left** or **right** of the name, or turn it **off**.
- Show one **gamemode** per tier list, or the player's **highest** tier. If a player isn't ranked in your gamemode, QTiers can fall back to their highest tier (*Never*, *If not ranked in mode*, *Always*, as in TierTagger).
- Every tier list uses **its own gamemode icons** from its own website.
- Tier colors come from **MCPVP**, from HT1 gold down to LT6 brown. Retired tiers show as `RHT1` in light blue.
- Tiers are **saved between sessions**, so they show the moment you join and refresh in the background.

### Your own name in F5
In third person you see your own nametag with your tiers, like the WhoAmI mod.

![Own nametag with tiers in F5](docs/f5-own-name.png)

### Opponent HUD
When you hit a player, a small box shows their tiers on every site for 10 seconds.

![Opponent HUD](docs/opponent-hud.png)

On the **Opponent HUD** settings page you can change its scale, background, border and text, and press **Move** to drag the box anywhere on the screen. It stays in the same spot on any resolution or GUI scale.

<p>
  <img src="docs/hud-settings.png" width="49%" alt="Opponent HUD settings">
  <img src="docs/move-hud.png" width="49%" alt="Moving the opponent HUD">
</p>

### Player profiles
`/qtiers <player>` opens a profile with a full-body skin render and one block for each of the six sites: rank, points and region, then every kit the player is ranked in with its tier, best first. Hover a kit for its peak tier. **NameMC** opens the player's NameMC page, and **Classic view** switches back to the original profile screen. To open a profile you can also:
- press **H** for the player nearest to you,
- click a player's name in chat,
- type a name into the search box on the profile or settings screen and press Enter.

### Online players
`/qtiers list` shows everyone on the server, strongest first, with each site's tier in its own column. Click a name to open their profile.

![Online players](docs/online-players.png)

### Leaderboards
`/qtiers top` shows the top players of **MCTiers**, **PvPTiers** or **SubTiers**, overall or for one gamemode, and the top 50 of each **Minemen** Modern ladder with their rating. Click a name to open their profile. PVPHQ and MCPVP have no public leaderboard, so they aren't included.

![MCTiers overall leaderboard](docs/leaderboard.png)

### Compare players
`/qtiers compare <player1> <player2>` puts two players side by side, site by site. When both are ranked in a gamemode, the better tier gets a ▲.

![qdran vs Reflex50](docs/compare.png)

### Settings
Open the settings with `/qtiers`, a keybind, or the Configure button in [Mod Menu](https://modrinth.com/mod/modmenu). The settings window has a page for each part of the mod:

| Page | What's on it |
|---|---|
| General | Turn QTiers, nametags, the tab list, your own name in F5 and clickable chat names on or off; refresh tiers; open online players and leaderboards |
| Tier lists | Each site's position (left, right or off) and gamemode, when to fall back to the highest tier, and whether to show retired tiers |
| Nametags | Gamemode icons, site labels (MCT / PVP / SUB / MC / HQ / MMT), bold tiers, `[HT3]` brackets, the separator and its color, background opacity and nametag height, with a live preview. **Nametag editor** opens your own tag drawn large, where you click a part to change it |
| Opponent HUD | On or off, position, scale, background opacity, border, accent title, text shadow and gamemode names, with a live preview |
| Theme | Dark, Midnight or Light style, 10 accent colors and corner roundness |

You can also search for a player from the top of the window.

<p>
  <img src="docs/settings.png" width="49%" alt="General settings">
  <img src="docs/tiers.png" width="49%" alt="Tier lists page: position and gamemode per site">
</p>
<p>
  <img src="docs/nametags.png" width="49%" alt="Nametags page with a live preview">
  <img src="docs/theme.png" width="49%" alt="Theme page">
</p>

![Nametag editor](docs/nametag-editor.png)

## Commands
| Command | What it does |
|---|---|
| `/qtiers <player>` | Opens that player's profile. Online names tab-complete. |
| `/qtiers list` | Shows everyone online with their tiers |
| `/qtiers top` | Opens the leaderboards |
| `/qtiers compare <a> <b>` | Compares two players |
| `/qtiers` or `/qtiers settings` | Opens the settings |
| `/qtiers reload` | Reloads the config and fetches tiers again |
| `/qtiers debug` | Writes what the server sends for names and the tab list to the log, for servers where tiers don't show |

## Keybinds
Set them under Options → Controls → QTiers.

| Action | Default |
|---|---|
| Open nearest player's profile | H |
| Open online players | unbound |
| Open leaderboards | unbound |
| Cycle the MCTiers / PvPTiers / SubTiers / MCPVP / PVPHQ / Minemen gamemode | unbound |
| Toggle QTiers | unbound |
| Open settings | unbound |

## Install
1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version.
2. Download a jar from the [latest release](https://github.com/Adrian1337afk/qtiers/releases/latest). The easiest is `qtiers-1.7.0_1.21-26.4.1.jar`, which works on every version from 1.21 to 26.4.1 and loads the right build by itself. There is also one jar per version:

   | Minecraft | Jar |
   |---|---|
   | 1.21 – 1.21.1 | `qtiers-1.7.0+1.21.1.jar` |
   | 1.21.2 – 1.21.3 | `qtiers-1.7.0+1.21.3.jar` |
   | 1.21.4 | `qtiers-1.7.0+1.21.4.jar` |
   | 1.21.5 | `qtiers-1.7.0+1.21.5.jar` |
   | 1.21.6 – 1.21.8 | `qtiers-1.7.0+1.21.8.jar` |
   | 1.21.9 – 1.21.10 | `qtiers-1.7.0+1.21.10.jar` |
   | 1.21.11 | `qtiers-1.7.0+1.21.11.jar` |
   | 26.1 – 26.1.2 | `qtiers-1.7.0+26.1.jar` |
   | 26.2 | `qtiers-1.7.0+26.2.jar` |
   | 26.3 | `qtiers-1.7.0+26.3.jar` |
   | 26.4 – 26.4.1 | `qtiers-1.7.0+26.4.jar` |

3. Put it and [Fabric API](https://modrinth.com/mod/fabric-api) in `.minecraft/mods`.
4. Optional: add [Mod Menu](https://modrinth.com/mod/modmenu) to open the settings from the mod list.

## Build
```
gradlew collectJars
```
One jar per Minecraft version ends up in `build/libs/`. `gradlew universalJar` packs them into one jar for 1.21 – 26.4.1 in `build/universal/`. Shared code (APIs, parsers, config, cache) lives in `common/`; each version's Minecraft-facing code is in `versions/<minecraft>/`.

## Support
If you like QTiers, you can support its development on [GoFundMe](https://gofund.me/a3efe3c0c).

## Credits
- **Tier data:** the [MCTiers](https://mctiers.net/docs/v2), [PvPTiers](https://pvptiers.com), [SubTiers](https://subtiers.net) and [PVPHQ](https://pvphq.com) APIs, and public [MCPVP](https://www.mcpvp.com) and [Minemen Club](https://minemen.club) pages (neither has an API).
- **Gamemode icons:** each tier list's own website. They belong to those sites.
- **Tier colors:** mcpvp.com.
- **Skin renders:** [Visage](https://visage.surgeplay.com), with [mc-heads](https://mc-heads.net) as the fallback.
- **Ideas:** the layout and profile screen come from [PvPTiers/Tiers](https://github.com/PvPTiers/Tiers), and showing your own name in F5 from [WhoAmI](https://modrinth.com/mod/whoami). QTiers uses no code or textures from either mod.

## License
QTiers is licensed under the [GNU GPL v3.0](LICENSE). The gamemode icons belong to their tier-list websites and are not covered by this license.
