# Audio sources

- `missile_flyby.wav`: "Rocket Fly By (8-bit)" by Person, from
  https://opengameart.org/content/rocket-fly-8-bit (CC0 1.0).
  Converted from the original 44.1 kHz mono WAV to 22.05 kHz mono PCM WAV.
  Time-compressed and faded to 1.2 seconds to match the missile flight.
  The clip is the rocket flying past; it contains no impact effect.
- `demolition.wav`: "paper_crushed_-_2.mp3" by Luckius, from
  https://opengameart.org/content/various-paper-sound-effects (CC0 1.0).
  Converted to 22.05 kHz mono PCM WAV, with a short fade and gain adjustment.
- `placement.wav`: "Click" by qubodup, from
  https://opengameart.org/content/click (CC0 1.0).
  Converted from 44.1 kHz 24-bit mono WAV to 22.05 kHz 16-bit mono PCM WAV.
- `fire.wav`: "Fire Crackling" by AntumDeluge, from
  https://opengameart.org/content/fire-crackling (CC0 1.0).
  Used as a looping fire ambience while the Fire event is active.
- `fire_roar.wav`: 22.05 kHz PCM16 copy of "The Fireplace 3.wav" by NoOneIsReal, from
  https://freesound.org/people/NoOneIsReal/sounds/387128/ (CC0 1.0).
  Used as the main, stronger fire layer while the Fire event is active.
- `missile_grid_impact.wav`: "Explosion" by TinyWorlds, from
  https://opengameart.org/content/explosion-0 (CC0 1.0).
  Converted to 22.05 kHz mono PCM WAV, softened and faded.
- `missile_shield_impact.wav`: "space shield sounds - 4.wav" by bart, from
  https://opengameart.org/content/space-ship-shield-sounds (CC0 1.0).
  Converted to 22.05 kHz mono PCM WAV, with a short fade and gain adjustment.
- `tsunami_wave.wav`: "wave_02_cc0-11505__transitking__wavesound.flac"
  by transitking, from https://opengameart.org/content/water-waves (CC0 1.0).
  Layered with "underwater_or_space_engine.ogg" by gmason, a filtered
  recording of the ocean on a windy day, from
  https://opengameart.org/content/underwater-or-space-engine-rumble
  (CC0 1.0). Mixed with generated low rumbles and surf, converted to
  22.05 kHz mono PCM WAV, and timed to the three-second animation.
- `hacker_intrusion.wav`: Original synthesized digital interference, low
  sweep, glitch clicks and warning tones; 22.05 kHz mono PCM WAV.
- `economic_boom.wav`: "Correct Bell" by Fupi, from
  https://opengameart.org/content/correct-bell (CC0 1.0), mixed with
  "Purchasing Sound Effect" by Spring Spring, from
  https://opengameart.org/content/purchasing-sound-effect (CC0 1.0).
  Converted to 22.05 kHz mono PCM WAV with a short fade.
- `energy_crisis_alarm.wav`: original synthesized electrical grid-failure cue
  created for this project; 22.05 kHz mono PCM WAV. It uses a descending power
  hum, short electrical crackles and a low shutdown impact instead of a siren.
  It plays once when an energy crisis begins.

- `nuclear_explosion.wav`: "Muffled Distant Explosion" by NenadSimic, from
  https://opengameart.org/content/muffled-distant-explosion (CC0 1.0).
  Used for nuclear-plant destruction. During this sound, long-running event
  audio such as the tsunami and fire ambience is temporarily ducked so the
  nuclear explosion remains dominant.
- `tick_advance.wav`: trimmed "Tick and Tock" recording by cemkalyoncu,
  from https://opengameart.org/content/tick-and-tock (CC0 1.0).
  A soft, very short clock-like transient used for Next Turn; playback is
  restarted instead of layered when the player clicks rapidly.
- `blackout.wav`: original synthesized power-collapse cue created for this
  project; 22.05 kHz mono PCM WAV. It plays once when a construction that was
  powered at the beginning of a tick is still present but loses power.
- `site_truck.wav` and `site_land.wav`: original OpenAI Sound
  effects edited for the insurance site. The engine is mixed with gravel at
  the tip of the dump bed. The impact marks the landing. Mono PCM16
  at 16 kHz.

- `grid_expansion.wav`: original synthesized futuristic expansion cue created
  for this project; 22.05 kHz mono PCM WAV. A rising electronic sweep and
  short high-frequency chime play exactly when the grid grows to its next size.
- `mail_notification.wav`: `ui-chime-24` from SFXMint (CC0 1.0),
  https://sfxmint.com/sounds/ui-chime-24 . The included PCM16 WAV copy is
  the publicly mirrored/resampled version documented by the AIQSA project;
  it is used as the short incoming-mail bell.
- `mail_dock.wav`: `rollover1.wav` from Kenney's "UI SFX Set" (CC0 1.0),
  mirrored in the V-Sekai repository. It is used as the subtle UI cue while
  the mailbox folds into the bottom-right corner.
- `save_game_camera.wav`: `Shutter-02.wav` from the Kinoma camera sample,
  https://github.com/Kinoma/KPR-examples/tree/master/camera (Apache License 2.0).
  This is a short, clean camera-app shutter cue used when a manual game save
  completes successfully.


## Earthquake

- `earthquake_rumble.wav`: "Cinematic Rumble.flac" by qubodup.
- Source: https://freesound.org/people/qubodup/sounds/184936/
- Download: https://cdn.freesound.org/previews/184/184936_71257-hq.mp3
- License: CC0 1.0, https://creativecommons.org/publicdomain/zero/1.0/
- Adaptation: high-quality MP3 preview converted to mono PCM WAV, 44.1 kHz,
  trimmed to 5.8 seconds, with a 0.18-second fade-in and 1.3-second fade-out.
  Gain increased by 40%, with peaks limited to 0.95 to avoid clipping.
  The sound begins with the shake and ends with the animation.

## Main menu and defeat

Three original effects were generated for this game with OpenAI Sound.
The clips were trimmed, adjusted for volume and exported as 44.1 kHz mono PCM16 WAV files.

- `resume_game.wav` gives a short, rising electronic cue when resuming play.
- `load_game.wav` gives a mechanical click when loading a saved city.
- `defeat.wav` combines a low impact with a fading power-down effect on the defeat screen.

## Day and night, navigation

Original recordings generated with OpenAI Sound. The ambient tracks
are filtered, leveled mono PCM16 WAVs at 22.05 kHz. The game switches them with short fades using the sky clock.
The short menu effects are trimmed mono PCM16 WAV files. These use 44.1 kHz.

- `ambient_dawn.wav` — overlapping songbird calls.
- `ambient_day.wav` — distant traffic. Alternatives are rustling leaves in
  `day_park.wav` and a courtyard fountain in `day_plaza.wav`.
- `day_steps.wav`, `day_bike.wav`, `day_tram.wav`, `day_car.wav`, `day_square.wav`,
  `day_doves.wav`, `day_fountain.wav` and `day_cafe.wav` are individual daytime
  effects (22.05 kHz mono PCM16). Voices and tableware are separate excerpts
  from the earlier terrace recording.
- `ambient_dusk.wav` — slow beach surf with distant gull calls.
- `ambient_night.wav` — a cricket and a cicada alternate over a quiet, steady noise bed. The two calls are separated by a three-second gap.
- `menu_home.wav` — short soft pop.
- `menu_restart.wav` — rewind and click.
- `menu_new_game.wav` — rising glassy pop.
- `menu_achievements.wav` — small metallic clinks when opening the list.

## Lodge invitation

`parchment.wav` is an original paper unfurling effect generated with OpenAI
Sound, trimmed to match the one-second opening animation (44.1 kHz mono PCM16).

## Sea monster

Original instrumental music and water effects generated with OpenAI Sound.

- `sea_theme.wav` — 32-second orchestral pirate theme, 22.05 kHz mono PCM16.
  Repeats while the sea is visible, replacing the city ambience.
- `sea_breach.wav` — rising spray as the creature breaks the surface.
- `sea_plunge.wav` — heavier splash on contact with the water, louder after a roll.

Both splashes are trimmed 44.1 kHz mono PCM16 effects.

## Rain

`city_rain.wav` is an original rainfall recording generated with OpenAI Sound.
It was filtered, levelled and crossfaded into a 20-second loop (22.05 kHz mono
PCM16). Its volume follows the rain, leaving room for game effects.

`wet_tires.wav` is a short passing tire spray effect generated with OpenAI
Sound, filtered and faded to mono PCM16 at 22.05 kHz. A moving car can trigger
it during rain, with at least eleven seconds between passes.

## Snow

`snow_bells.wav` is an original 20-second sleigh bell effect generated with OpenAI
Sound, levelled and exported as 22.05 kHz mono PCM16. It follows the intensity
of the snowfall, while the regular ambient track continues at a lower volume.

## UFO encounter

The two existing effects, `ufo_powerdown.mp3` and `ufo_howl.mp3`, are played
from PCM16 WAV copies at 44.1 kHz to avoid a dependency on an MP3 decoder.

## Coastal storm

`thunder.wav` is a single original thunderclap generated with OpenAI Sound,
filtered below 32 Hz and exported as 22.05 kHz mono PCM16. Playback follows
the distance and direction of each visible strike.

## Police patrol

`police_siren.wav` is an original 3.4-second rising and falling siren generated
with OpenAI Sound. High-pass filtered at 110 Hz and faded in and out, mono PCM16
at 22.05 kHz. It loops only during a pursuit, with stereo panning at onset.

## Fire brigade

`fire_siren.wav` and `fire_hose.wav` are original effects generated with OpenAI
Sound. Both are edited as 2.5-second loops in 22.05 kHz mono PCM16. The two-tone
siren fades as the engine arrives. The spray follows the visible water jets.

## Sea monster encounter

`sea_monster.wav` is an original instrumental cue generated with OpenAI Sound.
The brass, strings and low drums were pitched down, retimed and faded to match
the three jumps of the 10.05-second encounter. Stereo PCM16 at 44.1 kHz.

## Harbor, referee and missile defense

Original effects generated with OpenAI Sound, edited and mixed in mono PCM16 at
22.05 kHz. The referee uses one isolated whistle for `kickoff.wav` and two short
blasts followed by one long blast for `full_time.wav`. The arrival horn is
`liner_horn.wav`, the register and coin chimes are `cargo_paid.wav` and the
shield recharge is `shield_charge.wav`. The four `bite_*.wav` cues distinguish
a metal cargo hull, breaking timber, a speedboat motor and a yacht.
