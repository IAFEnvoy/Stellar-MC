# Stellar

**Stellar replaces Minecraft’s sky with a simulated universe.** In the default Solar System, you see the sky from Earth
in the Overworld and from the Moon in the End. Both dimensions share the same planets, moons, and Sun. What you see
depends on where you stand in that system and how much time has passed.

## Your first night with a telescope

Craft an **Astronomical Telescope** by placing three items in a single column on a crafting table. Put an **Amethyst Shard** at the
top, a **Spyglass** in the middle, and a **Copper Ingot** at the bottom.

Hold right-click to look through the telescope. It starts at **8×**. Scroll the mouse wheel to zoom from **1× to
1,024×**. Find a bright point at low magnification, center it, then zoom in. If you’ve found Saturn, look for its rings.
If you’ve found Jupiter, try counting its moons. The view turns with the sky while you observe, so you can keep
the same area in sight.

Combine a Telescope, a Gold Ingot, and an Eye of Ender in any arrangement to craft an **Advanced Telescope**. Aim at a
planet or moon to see its name, distance, and angular size beside the crosshair. Aim at a background star to see its
name, apparent magnitude, and estimated distance when available. Stellar includes English and Simplified Chinese
names for 47 familiar stars, including Sirius (天狼星), Vega (织女星), Altair (牛郎星), and Polaris (北极星).
Stars without a localized name display their HIP or Gaia DR3 number.

**Be careful where you point it.** Looking directly at a bright star through the telescope can temporarily blind your
character. Brighter stars cause longer blindness.

## What changes in the sky?

- **Moon phases** follow the positions of the Sun, Moon, and observer. The Moon has 16 phases.
- **Solar eclipses** dim the world as the Moon covers the Sun. Daylight returns as the Moon moves away.
- **Daylight** depends on which stars are above the horizon, how bright they are, and how far away they are. Faint
  planets fade into the daytime sky.
- **Black holes** bend the background sky around a dark center. Light from the far side of the spinning accretion disk
  appears above and below it.

## Five built-in skies

- **Solar System** (`stellar:solar`) — The default profile includes the Sun, all eight planets, Pluto, 22 moons, and a
  background of 5,046 stars from Stellarium’s Hipparcos/Gaia DR3 catalog.
- **Triple Star** (`stellar:triple`) — Watch three stars from a planet in a system where each body’s gravity affects the
  others.
- **Black Hole** (`stellar:black_hole`) — Get a clear view of the glowing accretion disk and gravitational lensing.
- **Ring** (`stellar:ring`) — Observe a central body and 48 satellites from the perspective of one of those satellites.
- **Fixed Sky** (`stellar:fixed`) — A single red object stays at a fixed angle above the horizon. A simple starting
  point for custom skies.

## Add a star catalog

On first startup, Stellar copies the bundled catalog and a README to `config/stellar/stars/`. To add stars, place
compatible Stellarium Hipparcos/Gaia DR3 `.cat` files in that folder and restart Minecraft. Each client reads its own
files, so use the same catalogs on every client for matching skies.

## Explore the universe in 3D

Server operators and single-player hosts with cheats enabled can open the interactive **3D star map** with
`/stellar universe`. Rotate the view and zoom in to inspect a planet and its moons. The map draws complete paths for
predefined orbits and trails of past positions for bodies moving under gravity. An arrow on your observation body shows
which way is straight up in your sky.

Anyone can use `/stellar profile list` to see available profiles and `/stellar profile get` to check the active profile
and its dimension assignments.

With command permissions, try `/stellar profile set stellar:triple` to switch to the three-star system. Use
`/stellar profile reset` to return to the configured default. Stellar resumes saved simulations when their physics
settings match the selected configuration.

## Build your own sky

Data packs can assign a different system and observation body to each dimension. Place objects at fixed positions,
define orbital paths, or let gravity determine how bodies move. Customize star colors, moon phases, black hole effects,
and choose a catalog, random stars, or a procedural Milky Way for the background.

The server saves the active simulation with the world. After editing a data pack, run `/reload` and then
`/stellar profile set <profile_id>` to apply the updated configuration. Changes to the physics settings start a new
simulation from the configured initial conditions.
