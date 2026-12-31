<h1 align="center">Death Replay</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.2-62B47A?style=for-the-badge">
  <img src="https://img.shields.io/badge/Fabric-client--side-DBB18C?style=for-the-badge">
  <img src="https://img.shields.io/github/v/release/milka161/death-replay?style=for-the-badge&color=8b5cf6&label=release">
  <img src="https://img.shields.io/github/license/milka161/death-replay?style=for-the-badge&color=blue">
</p>

You died, but how? This mod shows the last seconds again from the outside, in slow motion at the end. For Minecraft 26.2 (Fabric).

It is client side only. The server does not need the mod.

<p align="center">
  <img src="docs/demo.gif" width="90%" alt="A replay: a player fights a zombie while a creeper walks up from behind and explodes">
</p>

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api) for Minecraft 26.2.
2. Put the jar from the [latest release](../../releases/latest) into your `mods` folder.

## Use

There is nothing to press. The replay starts by itself on the death screen. **Respawn** can be clicked the whole time, **Skip replay** ends it and **Watch replay** plays it again.

| Command | What it does |
| --- | --- |
| `/deathreplay seconds <3-30>` | How much of your life is kept, 10 seconds by default |
| `/deathreplay slowmotion` | Switch the slow motion on and off |
| `/deathreplay auto` | Start by itself, or wait for the button |

## What it shows

- You, other players, mobs, items and arrows within 40 blocks, up to 60 at once.
- Blocks that were broken or placed. An explosion happens again in front of you.
- The camera looks for a free place and stays out of walls and inside tunnels.

It only shows what your own game knew. Something that was too far away for the server to tell you about is missing. Particles, sounds and changes to chests, signs and the like are not replayed.

The replay is only on your screen. The world goes on while you watch, and your items on the ground despawn as usual, so do not watch forever.

## Build

Needs Java 25 and Gradle 9.6.

```
gradle build
```

`python tools/playtest.py zombie creeper cave edges` plays the test scenes in the real game. `python tools/playtest.py film` followed by `python tools/film.py` makes the GIF.

## License

MIT
