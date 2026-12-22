<div align="center">

![header](/screenshots/header_small.png)
# Explanation Stone
#### English|[Chinese](/README.md)
![Static Badge](https://img.shields.io/badge/Build-Passing-green?logo=github)
![Static Badge](https://img.shields.io/badge/License-MIT-blue)
![Static Badge](https://img.shields.io/badge/Minecraft-1.21.1-green)
![Static Badge](https://img.shields.io/badge/Neoforge-1.21.1%2B-orange)

![Explanation Stone](screenshots/itemsv2.png)
</div>

A NeoForge 1.21.1 mod: a stone that plays music, a USB drive that stores playlists, and a cobblestone armor set.

## Contents

- **Explanation Stone**: a music-playing stone, crafted from a note block, cobblestone and redstone dust; audio plays through Minecraft's native sound engine (jukebox-style 3D attenuation) and works on Create: Aeronautics physics structures
- **USB Drive**: crafted from an iron ingot + redstone dust; right-click air to edit the playlist (select, reorder, play mode, right-click/redstone mode), right-click the stone to insert it; drop `.ogg` files into `config/explainationstone/music/`
- **Praise Bell**: wall-mounted speaker with the same features as the Explanation Stone; crafted from iron ingots, a note block and redstone dust
- **Raw Stone Armor**: crafted from cobblestone


| Item               | Recipe                                          |
|--------------------|-------------------------------------------------|
| Explanation Stone  | ![Recipe](/screenshots/speaker_recipie.png)     |
| Songmei Bell       | ![Recipe](/screenshots/songmeibell_recipie.png) |
| USB Drive          | ![Recipe](/screenshots/usb_recipie.png)         |
| Raw Stone Helmet   | ![Recipe](/screenshots/helmet_recipie.png)      |
| Raw Stone Armor    | ![Recipe](/screenshots/chestplate_recipie.png)  |
| Raw Stone Leggings | ![Recipe](/screenshots/leggings_recipie.png)    |
| Raw Stone Boots    | ![Recipe](/screenshots/boots_recipie.png)       |

## Build

```bash
gradlew build      # output: build/libs/explainationstone-2.0.0.jar
gradlew runClient  # dev client
```

Requires JDK 21 and NeoForge 21.1.268.

## License

#### MIT
Audio is decoded by Minecraft's built-in Ogg Vorbis sound engine (OpenAL 3D audio).
