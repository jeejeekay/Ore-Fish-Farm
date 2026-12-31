#!/usr/bin/env bash
# Furnished scenes for the mod's web pages (Gallery), drawn at 3840x2160 and halved so edges are smooth.
sudo apt-get update -qq > /dev/null 2>&1
sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libopenal1 imagemagick > /dev/null 2>&1
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
rm -rf run/demo; mkdir -p run/demo/saves "$OUT/gallery"
printf '%s\n' onboardAccessibility:false skipMultiplayerWarning:true tutorialStep:none narrator:0 soundCategory_master:0.0 guiScale:7 \
  renderDistance:7 simulationDistance:6 maxFps:60 fullscreen:false pauseOnLostFocus:false bobView:false enableVsync:false graphicsMode:1 \
  ao:true gamma:1.0 mipmapLevels:4 entityShadows:true 'renderClouds:"true"' > run/demo/options.txt
cp -r run/selftest/world run/demo/saves/demo; rm -f run/demo/saves/demo/session.lock
timeout 1800 xvfb-run -a -s "-screen 0 3840x2160x24 +extension GLX +render" ./gradlew runDemoClient -Pdemo=gallery -PdemoWidth=3840 -PdemoHeight=2160 --console=plain > "$RUNNER_TEMP/gallery.log" 2>&1 < /dev/null
echo "client exit code $?"
tail -150 "$RUNNER_TEMP/gallery.log" > "$OUT/gallery/run.log"
cp run/demo/crash-reports/* "$OUT/gallery/" 2>/dev/null
cp run/demo/demo.txt "$OUT/gallery/" 2>/dev/null; cat run/demo/demo.txt
ls run/demo/screenshots | wc -l
for f in run/demo/screenshots/*.png; do convert "$f" -filter Box -resize 1920x1080 -quality 95 -sampling-factor 1x1 "$OUT/gallery/$(basename "${f%.png}").jpg"; done
grep -q "^RESULT PASS" run/demo/demo.txt
