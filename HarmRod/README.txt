HARM ROD (Paper / Spigot plugin for Aternos)
============================================

This is SOURCE CODE. Aternos needs a built .jar file. Two ways to get one:

WAY 1 - GitHub builds it for you (nothing to install)
1. Make a free account at github.com and click New repository (any name).
2. Upload everything from this folder into it (drag and drop the files AND the
   folders: src, pom.xml, .github). The ".github" folder must be included.
   If your browser skips the hidden ".github" folder: click "Add file" ->
   "Create new file", type  .github/workflows/build.yml  as the name, and paste
   in the contents of that file from this zip.
3. Click the "Actions" tab. The build starts by itself (about 1-2 minutes).
4. Click the finished run, scroll to "Artifacts", download "HarmRod-jar".
   Unzip it: inside is HarmRod-1.0.0.jar.
   If the run shows a red X, copy the error and send it to me.

WAY 2 - on your PC
Install Java 21 and Maven, open a terminal in this folder, run:  mvn package
The jar is in the target folder: HarmRod-1.0.0.jar

PUTTING IT ON ATERNOS
1. Your server software must be Paper or Spigot (not Vanilla or Fabric).
   Change it on the Aternos "Software" page if needed.
2. Aternos -> your server -> Files -> open the "plugins" folder -> Upload the jar.
3. Start the server. You must be OP.

USING IT
- /harmrod            gives you the rod (1 durability left)
- Aim at a block and cast it. The rod breaks and 350 splash + 80 lingering
  potions of Harming II start falling straight down in rings above the spot.
- /harmrod reload     reloads plugins/HarmRod/config.yml

SETTINGS (plugins/HarmRod/config.yml, no rebuild needed)
Number of potions, circle radius (30), ring spacing, drop height, bowl shape, speed.

WARNING: Harming II kills players fast (and heals undead mobs). Only use it on a
server where everybody is OK with it. If you stand under it, it hits you too.
