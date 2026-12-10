[![Support me on Ko-fi](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/donate/kofi-singular-alt_vector.svg)](https://ko-fi.com/derexxd) 

> If this project helped you, please consider leaving some stars [on the Github](https://github.com/Derec-Mods)! 

Lightweight plugin that lets you use Riptide anywhere on dry land by holding a water bucket (or any configured item) in your off-hand, with full vanilla pull-back and release mechanics.

Designed to be simple, server-friendly, and as vanilla as possible using PacketEvents.

_This was created for use on my forever world, called "derex smp". Check it out in action, server ip: `mc.longhorns.dev`_

## Features
- Use Riptide anywhere by holding a `WATER_BUCKET` (or any configurable `offhand-item` in `config.yml`) in your off-hand
- Full vanilla pull-back animation and release-to-launch via per-player PacketEvents rain state (`BEGIN_RAINING` / `END_RAINING`)
- Configurable `charge-ticks` (default `10`), `power-multiplier` (default `1.0`), `riptide-ticks` (default `20`), and `riptide-damage` (default `8.0`)
- Fires `PlayerRiptideEvent`, triggers `startRiptideAttack` on 1.20.4+, plays level-matched Riptide sounds, and respects vanilla 1-durability and vehicle checks
- Cancels off-hand water placement while holding a Riptide trident + water bucket
- Compatible with multi-version Spigot/Paper servers (1.13–1.21.x+)

## Requirements
- [PacketEvents](https://modrinth.com/plugin/packetevents)

## Join our dev discord!  
![Discord](https://i.imgur.com/u3V5mdF.png)
[https://discord.gg/HM5XEe6pW6](https://discord.gg/HM5XEe6pW6)

## ❤️ Credits:

Developed by DerexXD

Inspired by [Transcending Trident](https://modrinth.com/mod/transcending-trident) by Serilum

Suggested by Phelix_X on the derex smp Discord

License: MIT
